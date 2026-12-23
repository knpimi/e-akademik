export type Role = "ADMIN" | "STAFF" | "RESIDENT";

export interface User {
  email: string;
  role: Role | null;
}

export interface Session extends User {
  exp: number; // sekundy od epoch
}

export class ApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

async function request(path: string, init: RequestInit = {}): Promise<unknown> {
  let res: Response;
  try {
    res = await fetch(path, {
      ...init,
      credentials: "include",
      headers: { "Content-Type": "application/json", ...init.headers },
    });
  } catch {
    throw new ApiError(0, "Nie można połączyć się z serwerem.");
  }
  if (!res.ok) throw new ApiError(res.status, `HTTP ${res.status}`);
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

function normalizeRole(value: unknown): Role | null {
  if (typeof value !== "string") return null;
  const r = value.replace(/^ROLE_/, "").toUpperCase();
  return r === "ADMIN" || r === "STAFF" || r === "RESIDENT" ? r : null;
}

function decodeJwtPayload(token: string): Record<string, unknown> {
  const base64 = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
  const json = decodeURIComponent(
    atob(base64)
      .split("")
      .map((c) => "%" + c.charCodeAt(0).toString(16).padStart(2, "0"))
      .join(""),
  );
  return JSON.parse(json);
}

export async function login(email: string, password: string): Promise<Session> {
  const data = (await request("/api/v1/auth/login", {
    method: "POST",
    body: JSON.stringify({ email, password }),
  })) as { token: string };

  const payload = decodeJwtPayload(data.token);
  return {
    email: String(payload.sub ?? email),
    role: normalizeRole(payload.role),
    exp: Number(payload.exp),
  };
}

export async function logout(): Promise<void> {
  await request("/api/v1/auth/logout", { method: "POST" });
}
