import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import {
  act,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react-native";
import { getResident, Resident } from "@/features/user/resident-api";
import { useSession } from "../../use-session";
import ProfileScreen from "./profile-screen";

jest.mock("@/features/user/resident-api", () => ({
  getResident: jest.fn(),
}));

jest.mock("../../use-session", () => ({
  useSession: jest.fn(),
}));

jest.mock("react-native-safe-area-context", () => ({
  useSafeAreaInsets: () => ({ top: 0, bottom: 0, left: 0, right: 0 }),
}));

const getResidentMock = jest.mocked(getResident);
const signOut = jest.fn(async () => {});

const resident: Resident = {
  id: "1",
  name: "Anna",
  surname: "Kowalska",
  universityName: "POLITECHNIKA_KRAKOWSKA",
  dormitoryName: "Bartek",
  roomNumber: 12,
};

async function renderScreen() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false, gcTime: 0 } },
  });

  return await render(
    <QueryClientProvider client={client}>
      <ProfileScreen userId="user-1" />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  getResidentMock.mockReset();
  signOut.mockReset();
  jest.mocked(useSession).mockReturnValue({
    token: "jwt",
    signIn: async () => {},
    signOut,
  });
});

test("shows a loading state while the resident request is in flight", async () => {
  let finish: (value: Resident) => void = () => {};
  getResidentMock.mockReturnValue(
    new Promise((resolve) => {
      finish = resolve;
    }),
  );

  await renderScreen();

  expect(screen.getByText("Loading...")).toBeTruthy();
  expect(getResidentMock).toHaveBeenCalledWith("user-1");

  await act(async () => {
    finish(resident);
  });
});

test("shows an error when the resident request fails", async () => {
  getResidentMock.mockRejectedValue(new Error("nope"));

  await renderScreen();

  expect(await screen.findByText("Error fetching resident data")).toBeTruthy();
});

test("renders the profile and signs out from the button", async () => {
  getResidentMock.mockResolvedValue(resident);

  await renderScreen();

  expect(await screen.findByText("Profil")).toBeTruthy();
  expect(screen.getByText("AK")).toBeTruthy();
  expect(screen.getByText("Anna Kowalska")).toBeTruthy();
  expect(screen.getByText("Politechnika Krakowska")).toBeTruthy();
  expect(screen.getByText("Bartek")).toBeTruthy();
  expect(screen.getByText("12")).toBeTruthy();
  expect(screen.getByText("Kontakt z administracją")).toBeTruthy();
  expect(screen.getByText("Regulamin")).toBeTruthy();

  fireEvent.press(screen.getByText("Wyloguj się"));

  await waitFor(() => expect(signOut).toHaveBeenCalledTimes(1));
});
