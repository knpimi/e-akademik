import { StyleSheet, Text, View } from "react-native";
import type { LaundrySlot } from "../types";
import Card from "@/components/ui/card";
import CancelButton from "./cancel-button";
import ReservationButton from "./reservation-button";

type Props = {
  slot: LaundrySlot;
  userId: string | null;
  date: string;
  roomNumber: string;
};

export default function SlotCard({ slot, userId, date, roomNumber }: Props) {
  const { status, timeSlot, reservedBy, slotNumber } = slot;
  const isMine = reservedBy.some((resident) => resident.userId === userId);
  const isAccepted = status === "ACCEPTED";
  const isMineAccepted = isAccepted && isMine;
  const isTaken = isAccepted && !isMine;

  return (
    <Card
      style={[
        styles.card,
        isTaken && styles.cardTaken,
        isMineAccepted && styles.cardMine,
      ]}
    >
      <View style={styles.time}>
        <Text
          style={[
            styles.startTime,
            isTaken && styles.textMuted,
            isMineAccepted && styles.textOnBlue,
          ]}
        >
          {timeSlot.startTime.slice(0, 5)}
        </Text>
        <Text style={[styles.endTime, isMineAccepted && styles.textOnBlue]}>
          – {timeSlot.endTime.slice(0, 5)}
        </Text>
      </View>

      {isTaken ? (
        <Text style={styles.label}>Zajęte</Text>
      ) : isMine ? (
        <View style={styles.mine}>
          <Text style={[styles.label, isMineAccepted && styles.textOnBlue]}>
            {isMineAccepted ? "Twoja rezerwacja" : "Oczekuje"}
          </Text>
          <CancelButton
            date={date}
            roomNumber={roomNumber}
            slotNumber={slotNumber}
            isAccepted={isMineAccepted}
          />
        </View>
      ) : (
        <ReservationButton
          date={date}
          roomNumber={roomNumber}
          slotNumber={slotNumber}
          timeSlot={timeSlot}
        />
      )}
    </Card>
  );
}

const styles = StyleSheet.create({
  card: {
    minHeight: 64,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 12,
    paddingVertical: 10,
    paddingLeft: 20,
    paddingRight: 12,
    borderWidth: 1,
    borderColor: "#E5E7EB",
  },
  cardTaken: {
    paddingRight: 20,
  },
  cardMine: {
    backgroundColor: "#445FA5",
    borderColor: "#445FA5",
  },
  time: {
    flexDirection: "row",
    alignItems: "baseline",
    gap: 6,
  },
  startTime: {
    fontSize: 18,
    fontWeight: "bold",
    color: "#111827",
  },
  endTime: {
    fontSize: 14,
    color: "#6B7383",
  },
  mine: {
    flexShrink: 1,
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  label: {
    flexShrink: 1,
    fontSize: 13,
    fontWeight: "500",
    color: "#6B7383",
    textAlign: "right",
  },
  textMuted: {
    color: "#6B7383",
  },
  textOnBlue: {
    color: "white",
  },
});
