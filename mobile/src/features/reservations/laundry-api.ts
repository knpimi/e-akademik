import { apiFetch } from "@/lib/api";
import { LaundryRoomsResponse } from "./types";

export async function getReservations(date: string) {
  const res = await apiFetch(`/api/v1/reservations/laundry/rooms?date=${date}`);

  if (!res.ok) throw new Error("Failed fetching reservation data");

  return (await res.json()) as LaundryRoomsResponse;
}
