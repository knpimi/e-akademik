import { render, screen } from "@testing-library/react-native";
import { useSession } from "@/features/user/use-session";
import ProfileScreenWrapper from "./profile-screen-wrapper";

jest.mock("@/features/user/use-session", () => ({
  useSession: jest.fn(),
}));

jest.mock("./profile-screen", () => {
  const { Text } = require("react-native");
  return {
    __esModule: true,
    default: ({ userId }: { userId: string }) => (
      <Text>{`user ${userId}`}</Text>
    ),
  };
});

function tokenWithUserId(userId: string): string {
  const encode = (value: string) =>
    btoa(value).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
  const header = encode(JSON.stringify({ alg: "none", typ: "JWT" }));
  const body = encode(JSON.stringify({ userId }));
  return `${header}.${body}.signature`;
}

beforeEach(() => {
  jest.mocked(useSession).mockReturnValue({
    token: null,
    signIn: async () => {},
    signOut: async () => {},
  });
});

test("renders nothing for a token without a user id", async () => {
  jest.mocked(useSession).mockReturnValue({
    token: tokenWithUserId(undefined as unknown as string),
    signIn: async () => {},
    signOut: async () => {},
  });

  await render(<ProfileScreenWrapper />);

  expect(screen.toJSON()).toBeNull();
});

test("passes the user id from the token to the profile screen", async () => {
  jest.mocked(useSession).mockReturnValue({
    token: tokenWithUserId("user-7"),
    signIn: async () => {},
    signOut: async () => {},
  });

  await render(<ProfileScreenWrapper />);

  expect(screen.getByText("user user-7")).toBeTruthy();
});
