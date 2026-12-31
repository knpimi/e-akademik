import { apiFetch } from "@/lib/api";
import { cancelReservation, getReservations, reserveSlot } from "./laundry-api";

jest.mock("@/lib/api", () => ({
  apiFetch: jest.fn(),
}));

const apiFetchMock = jest.mocked(apiFetch);
const slot = { date: "2026-12-30", roomNumber: "211", slotNumber: 0 };

function response(status: number, body?: unknown): Response {
  return {
    status,
    ok: status >= 200 && status < 300,
    json: async () => body,
  } as Response;
}

beforeEach(() => {
  apiFetchMock.mockReset();
});

test("fetches reservations for the given day", async () => {
  apiFetchMock.mockResolvedValue(response(200, { rooms: { "211": [] } }));

  await expect(getReservations("2026-12-30")).resolves.toEqual({
    rooms: { "211": [] },
  });
  expect(apiFetchMock).toHaveBeenCalledWith(
    "/api/v1/reservations/laundry/rooms?date=2026-12-30",
  );
});

test("reserves a slot with POST", async () => {
  apiFetchMock.mockResolvedValue(response(201));

  await reserveSlot(slot);

  expect(apiFetchMock).toHaveBeenCalledWith("/api/v1/reservations/laundry", {
    method: "POST",
    body: slot,
  });
});

test("cancels a reservation with DELETE", async () => {
  apiFetchMock.mockResolvedValue(response(200));

  await cancelReservation(slot);

  expect(apiFetchMock).toHaveBeenCalledWith(
    "/api/v1/reservations/laundry?date=2026-12-30&roomNumber=211&slotNumber=0",
    { method: "DELETE" },
  );
});

test("throws when the server rejects a request", async () => {
  apiFetchMock.mockResolvedValue(response(400));

  await expect(getReservations("2026-12-30")).rejects.toThrow();
  await expect(reserveSlot(slot)).rejects.toThrow();
  await expect(cancelReservation(slot)).rejects.toThrow();
});
