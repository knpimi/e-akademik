function decodeJwtPayload(token: string): {
  exp?: number;
  role?: string;
  userId?: string;
} {
  const part = token.split(".")[1];

  if (!part) throw new Error("malformed jwt");

  const json = atob(part.replace(/-/g, "+").replace(/_/g, "/"));
  return JSON.parse(json);
}

export function jwtExpiryMs(token: string): number | null {
  try {
    const exp = decodeJwtPayload(token).exp;
    if (typeof exp !== "number") return null;
    return exp * 1000;
  } catch {
    return null;
  }
}
export function isJwtExpired(token: string, nowMs = Date.now()) {
  const expMs = jwtExpiryMs(token);
  return expMs === null || expMs <= nowMs;
}

export function getUserIdFromJwt(token: string | null): string | null {
  try {
    if (token === null) return null;
    const userId = decodeJwtPayload(token).userId;
    if (typeof userId !== "string") return null;
    return userId;
  } catch {
    return null;
  }
}

export function getRoleFromJwt(token: string | null): string | null {
  try {
    if (token === null) return null;
    const role = decodeJwtPayload(token).role;
    if (typeof role !== "string") return null;
    return role;
  } catch {
    return null;
  }
}
