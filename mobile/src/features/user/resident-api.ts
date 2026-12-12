import { apiFetch } from "@/lib/api";

export type Resident = {
  id: string;
  name: string;
  surname: string;
  universityName: string;
  dormitoryName: string;
  roomNumber: number;
};

export async function getResident(id: string): Promise<Resident> {
  const res = await apiFetch(`/api/v1/user/resident/${id}`);

  if (!res.ok) throw new Error("Failed fetching resident data");

  return (await res.json()) as Resident;
}
