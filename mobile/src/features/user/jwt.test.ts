import {
  getRoleFromJwt,
  getUserIdFromJwt,
  isJwtExpired,
  jwtExpiryMs,
} from "./jwt";

const HOUR_MS = 60 * 60 * 1000;
const NOW_MS = Date.UTC(2026, 0, 1, 12, 0, 0);

function base64Url(value: string): string {
  return btoa(value).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function makeToken(payload: object): string {
  const header = base64Url(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const body = base64Url(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function tokenExpiringAt(expMs: number): string {
  return makeToken({ exp: expMs / 1000 });
}

describe("jwt", () => {
  it("token expiring at 13:00 is unexpired at 12:00", () => {
    const token = tokenExpiringAt(NOW_MS + HOUR_MS);

    expect(jwtExpiryMs(token)).toBe(NOW_MS + HOUR_MS);
    expect(isJwtExpired(token, NOW_MS)).toBe(false);
  });

  it.each([
    ["12:00", NOW_MS],
    ["11:00", NOW_MS - HOUR_MS],
  ])("token expiring at %s is expired at 12:00", (_label, expMs) => {
    const token = tokenExpiringAt(expMs);

    expect(isJwtExpired(token, NOW_MS)).toBe(true);
  });

  it.each([
    ["no exp", makeToken({ role: "admin" })],
    ["abc string", "abc"],
    ["payload is not JSON", `header.${base64Url("not json")}.signature`],
  ])(
    "%s: expiry can't be read, so the token is treated as expired",
    (_label, token) => {
      expect(jwtExpiryMs(token)).toBeNull();
      expect(isJwtExpired(token, NOW_MS)).toBe(true);
    },
  );

  it.each([
    ["RESIDENT", makeToken({ role: "RESIDENT" }), "RESIDENT"],
    ["STAFF", makeToken({ role: "STAFF" }), "STAFF"],
    ["no role claim", makeToken({ userId: "u1" }), null],
    ["role is not a string", makeToken({ role: 1 }), null],
    ["garbage token", "abc", null],
    ["null token", null, null],
  ])("role from token: %s", (_label, token, expected) => {
    expect(getRoleFromJwt(token)).toBe(expected);
  });

  it.each([
    ["userId present", makeToken({ userId: "u1" }), "u1"],
    ["no userId claim", makeToken({ role: "RESIDENT" }), null],
    ["userId is not a string", makeToken({ userId: 42 }), null],
    ["garbage token", "abc", null],
    ["null token", null, null],
  ])("userId from token: %s", (_label, token, expected) => {
    expect(getUserIdFromJwt(token)).toBe(expected);
  });
});
