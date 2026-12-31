import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen } from "@testing-library/react-native";
import { SafeAreaProvider } from "react-native-safe-area-context";
import { hideToast, ToastHost } from "@/components/ui/toast";
import { useSession } from "@/features/user/use-session";
import {
  cancelReservation,
  getReservations,
  reserveSlot,
} from "../laundry-api";
import type { LaundryRoomsResponse, LaundrySlot } from "../types";
import formatDate from "../utils/format-date";
import getWeekDays from "../utils/get-week-days";
import ReservationsScreenWrapper from "./reservations-screen-wrapper";

jest.mock("../laundry-api", () => ({
  getReservations: jest.fn(),
  reserveSlot: jest.fn(),
  cancelReservation: jest.fn(),
}));

jest.mock("@/features/user/use-session", () => ({
  useSession: jest.fn(),
}));

jest.mock("expo-router", () => ({
  useIsFocused: () => true,
}));

const getReservationsMock = jest.mocked(getReservations);
const reserveSlotMock = jest.mocked(reserveSlot);
const cancelReservationMock = jest.mocked(cancelReservation);

const SAFE_AREA = {
  frame: { x: 0, y: 0, width: 390, height: 844 },
  insets: { top: 0, bottom: 0, left: 0, right: 0 },
};

const [today, tomorrow] = getWeekDays();
const TOMORROW_LABEL = ["Nd", "Pn", "Wt", "Śr", "Cz", "Pt", "So"][
  tomorrow.getDay()
];

const me = {
  userId: "me",
  name: "Anna",
  surname: "Kowalska",
  roomNumber: "12",
};
const neighbour = {
  userId: "neighbour",
  name: "Jan",
  surname: "Nowak",
  roomNumber: "14",
};

const openSlot: LaundrySlot = {
  reservedRoomNumber: "211",
  slotNumber: 1,
  timeSlot: { startTime: "09:00:00", endTime: "11:00:00" },
  status: "OPEN",
  reservedBy: [],
  approvedBy: null,
};
const myPendingSlot: LaundrySlot = {
  ...openSlot,
  status: "RESERVED",
  reservedBy: [me],
};
const myAcceptedSlot: LaundrySlot = { ...myPendingSlot, status: "ACCEPTED" };

function rooms(...slots: LaundrySlot[]): LaundryRoomsResponse {
  return { rooms: { "211": slots } };
}

async function renderScreen() {
  const client = new QueryClient({
    defaultOptions: {
      queries: { retry: false, gcTime: 0 },
      mutations: { gcTime: 0 },
    },
  });

  await render(
    <QueryClientProvider client={client}>
      <SafeAreaProvider initialMetrics={SAFE_AREA}>
        <ReservationsScreenWrapper />
        <ToastHost />
      </SafeAreaProvider>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  hideToast();
  getReservationsMock.mockReset();
  reserveSlotMock.mockReset();
  cancelReservationMock.mockReset();
  jest.mocked(useSession).mockReturnValue({
    token: `header.${btoa(JSON.stringify({ userId: "me" }))}.signature`,
    signIn: async () => {},
    signOut: async () => {},
  });
});

describe("slot states", () => {
  test("open slot can be reserved", async () => {
    getReservationsMock.mockResolvedValue(rooms(openSlot));
    await renderScreen();

    expect(await screen.findByText("Zarezerwuj")).toBeTruthy();
    expect(screen.getByText("09:00")).toBeTruthy();
  });

  test("slot requested only by someone else can still be reserved", async () => {
    getReservationsMock.mockResolvedValue(
      rooms({ ...openSlot, status: "RESERVED" }),
    );
    await renderScreen();

    expect(await screen.findByText("Zarezerwuj")).toBeTruthy();
    expect(screen.queryByText("Oczekuje")).toBeNull();
  });

  test("my pending request is not shown as a reservation", async () => {
    getReservationsMock.mockResolvedValue(rooms(myPendingSlot));
    await renderScreen();

    expect(await screen.findByText("Oczekuje")).toBeTruthy();
    expect(screen.queryByText("Twoja rezerwacja")).toBeNull();
    expect(screen.getByText("Anuluj")).toBeTruthy();
  });

  test("my accepted reservation can be cancelled", async () => {
    getReservationsMock.mockResolvedValue(rooms(myAcceptedSlot));
    await renderScreen();

    expect(await screen.findByText("Twoja rezerwacja")).toBeTruthy();
    expect(screen.getByText("Anuluj")).toBeTruthy();
  });

  test("slot accepted for someone else has no actions", async () => {
    getReservationsMock.mockResolvedValue(
      rooms({ ...openSlot, status: "ACCEPTED", reservedBy: [neighbour] }),
    );
    await renderScreen();

    expect(await screen.findByText("Zajęte")).toBeTruthy();
    expect(screen.queryByText("Zarezerwuj")).toBeNull();
    expect(screen.queryByText("Anuluj")).toBeNull();
  });

  test("only accepted slots are not counted as free", async () => {
    getReservationsMock.mockResolvedValue(
      rooms(
        openSlot,
        { ...myPendingSlot, slotNumber: 2 },
        { ...myAcceptedSlot, slotNumber: 3 },
      ),
    );
    await renderScreen();

    expect(await screen.findByText("2 wolne")).toBeTruthy();
  });
});

describe("reserving", () => {
  test("asks first, then reserves, shows a toast and refreshes", async () => {
    getReservationsMock
      .mockResolvedValueOnce(rooms(openSlot))
      .mockResolvedValue(rooms(myPendingSlot));
    reserveSlotMock.mockResolvedValue();
    await renderScreen();

    await fireEvent.press(await screen.findByText("Zarezerwuj"));

    expect(screen.getByText("Zarezerwować 09:00 - 11:00?")).toBeTruthy();
    expect(reserveSlotMock).not.toHaveBeenCalled();

    await fireEvent.press(screen.getAllByText("Zarezerwuj")[1]);

    expect(
      await screen.findByText("Wysłano, czeka na akceptację"),
    ).toBeTruthy();
    expect(await screen.findByText("Oczekuje")).toBeTruthy();
    expect(reserveSlotMock).toHaveBeenCalledTimes(1);
    expect(reserveSlotMock).toHaveBeenCalledWith({
      date: formatDate(today),
      roomNumber: "211",
      slotNumber: 1,
    });
  });

  test("dismissing the dialog sends nothing", async () => {
    getReservationsMock.mockResolvedValue(rooms(openSlot));
    await renderScreen();

    await fireEvent.press(await screen.findByText("Zarezerwuj"));
    await fireEvent.press(screen.getByText("Anuluj"));

    expect(screen.queryByText("Zarezerwować 09:00 - 11:00?")).toBeNull();
    expect(reserveSlotMock).not.toHaveBeenCalled();
  });

  test("without network shows an error and keeps the list", async () => {
    getReservationsMock
      .mockResolvedValueOnce(rooms(openSlot))
      .mockRejectedValue(new Error("network"));
    reserveSlotMock.mockRejectedValue(new Error("network"));
    await renderScreen();

    await fireEvent.press(await screen.findByText("Zarezerwuj"));
    await fireEvent.press(screen.getAllByText("Zarezerwuj")[1]);

    expect(
      await screen.findByText("Nie udało się zarezerwować terminu"),
    ).toBeTruthy();
    expect(screen.queryByText("Zarezerwować 09:00 - 11:00?")).toBeNull();
    expect(getReservationsMock).toHaveBeenCalledTimes(2);
    expect(screen.getByText("Zarezerwuj")).toBeTruthy();
  });
});

describe("cancelling", () => {
  test("asks first, then cancels, shows a toast and refreshes", async () => {
    getReservationsMock
      .mockResolvedValueOnce(rooms(myAcceptedSlot))
      .mockResolvedValue(rooms(openSlot));
    cancelReservationMock.mockResolvedValue();
    await renderScreen();

    await fireEvent.press(await screen.findByText("Anuluj"));

    expect(screen.getByText("Czy chcesz anulować rezerwację?")).toBeTruthy();
    expect(cancelReservationMock).not.toHaveBeenCalled();

    await fireEvent.press(screen.getByText("Tak, anuluj"));

    expect(await screen.findByText("Rezerwacja anulowana")).toBeTruthy();
    expect(await screen.findByText("Zarezerwuj")).toBeTruthy();
    expect(cancelReservationMock).toHaveBeenCalledTimes(1);
    expect(cancelReservationMock).toHaveBeenCalledWith({
      date: formatDate(today),
      roomNumber: "211",
      slotNumber: 1,
    });
  });

  test("going back keeps the reservation", async () => {
    getReservationsMock.mockResolvedValue(rooms(myAcceptedSlot));
    await renderScreen();

    await fireEvent.press(await screen.findByText("Anuluj"));
    await fireEvent.press(screen.getByText("Wróć"));

    expect(screen.queryByText("Czy chcesz anulować rezerwację?")).toBeNull();
    expect(cancelReservationMock).not.toHaveBeenCalled();
  });

  test("shows an error when cancelling fails", async () => {
    getReservationsMock.mockResolvedValue(rooms(myAcceptedSlot));
    cancelReservationMock.mockRejectedValue(new Error("nope"));
    await renderScreen();

    await fireEvent.press(await screen.findByText("Anuluj"));
    await fireEvent.press(screen.getByText("Tak, anuluj"));

    expect(
      await screen.findByText("Nie udało się anulować rezerwacji"),
    ).toBeTruthy();
  });
});

describe("loading data", () => {
  test("shows an error when the first request fails", async () => {
    getReservationsMock.mockRejectedValue(new Error("network"));
    await renderScreen();

    expect(
      await screen.findByText("Nie udało się pobrać rezerwacji"),
    ).toBeTruthy();
  });

  test("old slots cannot be pressed while another day is loading", async () => {
    getReservationsMock
      .mockResolvedValueOnce(rooms(openSlot))
      .mockReturnValue(new Promise(() => {}));
    await renderScreen();
    await screen.findByText("Zarezerwuj");

    await fireEvent.press(screen.getByText(TOMORROW_LABEL));
    expect(getReservationsMock).toHaveBeenLastCalledWith(formatDate(tomorrow));

    await fireEvent.press(screen.getByText("Zarezerwuj"));

    expect(screen.queryByText("Zarezerwować 09:00 - 11:00?")).toBeNull();
  });

  test("switching the laundry room shows its slots", async () => {
    getReservationsMock.mockResolvedValue({
      rooms: { "211": [openSlot], "411": [myPendingSlot] },
    });
    await renderScreen();
    await screen.findByText("Pralnia 211");

    await fireEvent.press(screen.getByText("411"));

    expect(screen.getByText("Pralnia 411")).toBeTruthy();
    expect(screen.getByText("Oczekuje")).toBeTruthy();
  });
});
