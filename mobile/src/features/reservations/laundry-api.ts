import { apiFetch } from "@/lib/api";
import { LaundryRoomsResponse, ReserveSlotPayload } from "./types";

export async function getReservations(date: string) {
  const res = await apiFetch(`/api/v1/reservations/laundry/rooms?date=${date}`);

  if (!res.ok) throw new Error("Failed fetching reservation data");

  return (await res.json()) as LaundryRoomsResponse;
}

export async function reserveSlot(payload: ReserveSlotPayload) {
  const res = await apiFetch("/api/v1/reservations/laundry", {
    method: "POST",
    body: payload,
  });

  if (!res.ok) throw new Error("Failed reserving slot");
}

export async function cancelReservation({
  date,
  roomNumber,
  slotNumber,
}: ReserveSlotPayload) {
  const res = await apiFetch(
    `/api/v1/reservations/laundry?date=${date}&roomNumber=${encodeURIComponent(roomNumber)}&slotNumber=${slotNumber}`,
    { method: "DELETE" },
  );

  if (!res.ok) throw new Error("Failed cancelling reservation");
}
