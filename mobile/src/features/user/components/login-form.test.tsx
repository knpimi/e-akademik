import {
  act,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react-native";
import { hideToast, ToastHost } from "@/components/ui/toast";
import { login } from "@/features/user/user-api";
import { LoginForm } from "./login-form";
import { useSession } from "@/features/user/use-session";

jest.mock("@/features/user/user-api", () => ({
  login: jest.fn(),
}));

jest.mock("@/features/user/use-session", () => ({
  useSession: jest.fn(),
}));

const mockReplace = jest.fn();
jest.mock("expo-router", () => ({
  router: { replace: (...args: unknown[]) => mockReplace(...args) },
}));

function makeToken(role: string): string {
  const body = btoa(JSON.stringify({ userId: "u1", role }))
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");
  return `header.${body}.signature`;
}

const RESIDENT_TOKEN = makeToken("RESIDENT");
const STAFF_TOKEN = makeToken("STAFF");

const loginMock = jest.mocked(login);
const signIn = jest.fn(async () => {});

beforeEach(() => {
  hideToast();
  loginMock.mockReset();
  signIn.mockReset();
  signIn.mockImplementation(async () => {});
  mockReplace.mockReset();
  jest.mocked(useSession).mockReturnValue({
    token: null,
    signIn,
    signOut: async () => {},
  });
});

function renderForm() {
  return render(
    <>
      <LoginForm />
      <ToastHost />
    </>,
  );
}

async function fill(email: string, password: string) {
  await fireEvent.changeText(screen.getByLabelText("Email"), email);
  await fireEvent.changeText(screen.getByLabelText("Hasło"), password);
}

async function submit() {
  await act(async () => {
    fireEvent.press(screen.getByText("Zaloguj się"));
  });
}

test("asks for the email first when the whole form is empty", async () => {
  await renderForm();

  await submit();

  expect(screen.getByText("Wprowadź email")).toBeTruthy();
  expect(screen.queryByText("Wprowadź hasło")).toBeNull();
  expect(loginMock).not.toHaveBeenCalled();
});

test("stops on an invalid email", async () => {
  await renderForm();

  await fill("not-an-email", "password123");
  await submit();

  expect(screen.getByText("Wprowadź poprawny email")).toBeTruthy();
  expect(loginMock).not.toHaveBeenCalled();
});

test("does not validate password length client-side", async () => {
  loginMock.mockResolvedValue({ ok: false, reason: "bad_credentials" });
  await renderForm();

  await fill("ada@example.com", "abc");
  await submit();

  expect(loginMock).toHaveBeenCalledWith("ada@example.com", "abc");
  expect(screen.getByText("Zły email lub hasło")).toBeTruthy();
  expect(signIn).not.toHaveBeenCalled();
});

test("trims the email and signs in with the token from the server", async () => {
  loginMock.mockResolvedValue({ ok: true, token: RESIDENT_TOKEN });
  await renderForm();

  await fill("  ada@example.com  ", "password123");
  await submit();

  expect(loginMock).toHaveBeenCalledWith("ada@example.com", "password123");
  await waitFor(() => expect(signIn).toHaveBeenCalledWith(RESIDENT_TOKEN));
});

test("staff account: does not sign in and opens the wrong-role screen", async () => {
  loginMock.mockResolvedValue({ ok: true, token: STAFF_TOKEN });
  await renderForm();

  await fill("staff@example.com", "password123");
  await submit();

  await waitFor(() => expect(mockReplace).toHaveBeenCalledWith("/wrong-role"));
  expect(signIn).not.toHaveBeenCalled();
});

test("shows a network error and does not sign in", async () => {
  loginMock.mockResolvedValue({ ok: false, reason: "network" });
  await renderForm();

  await fill("ada@example.com", "password123");
  await submit();

  expect(screen.getByText("Nie można połączyć się z serwerem")).toBeTruthy();
  expect(signIn).not.toHaveBeenCalled();
});

test("unlocks the button when saving the session fails", async () => {
  loginMock.mockResolvedValue({ ok: true, token: RESIDENT_TOKEN });
  signIn.mockRejectedValueOnce(new Error("store"));
  await renderForm();

  await fill("ada@example.com", "password123");
  await submit();

  expect(screen.getByText("Nie można zalogować się")).toBeTruthy();
  expect(screen.getByText("Zaloguj się")).toBeTruthy();
});

test("disables the button while login is in flight", async () => {
  let finish: (value: { ok: true; token: string }) => void = () => {};
  loginMock.mockReturnValue(
    new Promise((resolve) => {
      finish = resolve;
    }),
  );
  await renderForm();

  await fill("ada@example.com", "password123");
  const first = fireEvent.press(screen.getByText("Zaloguj się"));
  await waitFor(() => expect(screen.getByText("Logowanie...")).toBeTruthy());
  await fireEvent.press(screen.getByText("Logowanie..."));

  expect(loginMock).toHaveBeenCalledTimes(1);
  await act(async () => {
    finish({ ok: true, token: RESIDENT_TOKEN });
  });
  await first;
  await waitFor(() => expect(signIn).toHaveBeenCalledWith(RESIDENT_TOKEN));
});
