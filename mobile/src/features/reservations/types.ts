export type ReservationStatus = "OPEN" | "RESERVED" | "ACCEPTED";

export type TimeSlot = {
  startTime: string;
  endTime: string;
};

export type SlotResident = {
  userId: string;
  name: string;
  surname: string;
  roomNumber: string;
};

export type SlotStaff = {
  userId: string;
  name: string;
  surname: string;
};

export type LaundrySlot = {
  reservedRoomNumber: string;
  timeSlot: TimeSlot;
  slotNumber: number;
  status: ReservationStatus;
  reservedBy: SlotResident[];
  approvedBy: SlotStaff | null;
};

export type LaundryRoomsResponse = {
  rooms: Record<string, LaundrySlot[]>;
};

export type ReserveSlotPayload = {
  date: string;
  roomNumber: string;
  slotNumber: number;
};
