const mockGetTokenSync = jest.fn();
const mockSaveToken = jest.fn();
const mockClearToken = jest.fn();
const mockQueryClear = jest.fn();

jest.mock("./user-session", () => ({
  getTokenSync: mockGetTokenSync,
  saveToken: mockSaveToken,
  clearToken: mockClearToken,
}));

jest.mock("../../lib/query-client-provider", () => ({
  queryClient: { clear: () => mockQueryClear() },
}));

const NOW = new Date("2026-01-01T12:00:00Z");

function base64Url(value: string): string {
  return btoa(value).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function makeJwt(
  expSeconds: number,
  userId: string | null = "user-1",
  role = "RESIDENT",
): string {
  const header = base64Url(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const payload =
    userId === null
      ? { exp: expSeconds, role }
      : { exp: expSeconds, userId, role };
  const body = base64Url(JSON.stringify(payload));
  return `${header}.${body}.sig`;
}

const nowSeconds = () => Math.floor(Date.now() / 1000);

function loadStore() {
  const { useSessionStore } =
    require("./session-store") as typeof import("./session-store");
  return useSessionStore;
}

beforeEach(() => {
  jest.useFakeTimers();
  jest.setSystemTime(NOW);
  jest.resetModules();

  mockGetTokenSync.mockReset().mockReturnValue(null);
  mockSaveToken.mockReset().mockResolvedValue(undefined);
  mockClearToken.mockReset().mockResolvedValue(undefined);
  mockQueryClear.mockReset();
});

afterEach(() => {
  jest.clearAllTimers();
  jest.useRealTimers();
});

describe("session store", () => {
  it("with an expired token on the phone: starts signed out and deletes the old token", () => {
    mockGetTokenSync.mockReturnValue(makeJwt(nowSeconds() - 3600));

    const store = loadStore();

    expect(store.getState().token).toBeNull();
    expect(mockClearToken).toHaveBeenCalledTimes(1);
  });

  it("with a token that has no user id: starts signed out and deletes it", () => {
    mockGetTokenSync.mockReturnValue(makeJwt(nowSeconds() + 3600, null));

    const store = loadStore();

    expect(store.getState().token).toBeNull();
    expect(mockClearToken).toHaveBeenCalledTimes(1);
  });

  it("with a staff token on the phone: starts signed out and deletes it", () => {
    mockGetTokenSync.mockReturnValue(
      makeJwt(nowSeconds() + 3600, "user-1", "STAFF"),
    );

    const store = loadStore();

    expect(store.getState().token).toBeNull();
    expect(mockClearToken).toHaveBeenCalledTimes(1);
  });

  it("with a valid token on the phone: keeps it, and the startup timer signs out on expiry", async () => {
    const token = makeJwt(nowSeconds() + 5);
    mockGetTokenSync.mockReturnValue(token);

    const store = loadStore();

    expect(store.getState().token).toBe(token);
    expect(mockClearToken).not.toHaveBeenCalled();

    await jest.advanceTimersByTimeAsync(5000);
    expect(store.getState().token).toBeNull();
    expect(mockClearToken).toHaveBeenCalledTimes(1);
  });

  it("with nothing on the phone: signIn saves the token and the store holds it", async () => {
    const token = makeJwt(nowSeconds() + 3600);
    const store = loadStore();
    expect(store.getState().token).toBeNull();

    await store.getState().signIn(token);

    expect(mockSaveToken).toHaveBeenCalledWith(token);
    expect(store.getState().token).toBe(token);
    expect(mockClearToken).not.toHaveBeenCalled();
  });

  it("after signIn the token expires in 5 seconds: the timer signs out and deletes the token", async () => {
    const token = makeJwt(nowSeconds() + 5);
    const store = loadStore();
    await store.getState().signIn(token);

    await jest.advanceTimersByTimeAsync(4999);
    expect(store.getState().token).toBe(token);
    expect(mockClearToken).not.toHaveBeenCalled();

    await jest.advanceTimersByTimeAsync(1);
    expect(store.getState().token).toBeNull();
    expect(mockClearToken).toHaveBeenCalledTimes(1);
  });

  it("signing in again replaces the timer: the old expiry no longer signs out", async () => {
    const store = loadStore();
    await store.getState().signIn(makeJwt(nowSeconds() + 5));
    const longer = makeJwt(nowSeconds() + 3600);
    await store.getState().signIn(longer);

    await jest.advanceTimersByTimeAsync(5000);

    expect(store.getState().token).toBe(longer);
    expect(mockClearToken).not.toHaveBeenCalled();
  });

  it("clearLocal cancels the timer: the token is deleted once, not again at expiry", async () => {
    const store = loadStore();
    await store.getState().signIn(makeJwt(nowSeconds() + 5));

    await store.getState().clearLocal();
    expect(mockClearToken).toHaveBeenCalledTimes(1);
    expect(mockQueryClear).toHaveBeenCalledTimes(1);

    await jest.advanceTimersByTimeAsync(5000);
    expect(mockClearToken).toHaveBeenCalledTimes(1);
  });

  it("signIn with an already expired token: signs out immediately", async () => {
    const store = loadStore();
    await store.getState().signIn(makeJwt(nowSeconds() - 10));

    await jest.advanceTimersByTimeAsync(0);

    expect(store.getState().token).toBeNull();
    expect(mockClearToken).toHaveBeenCalledTimes(1);
  });
});
