import { FlatList, StyleSheet, Text, View } from "react-native";
import type { LaundrySlot } from "../types";
import SlotCard from "./slot-card";
import formatFreeSlots from "../utils/format-free-slots";
import { useSession } from "@/features/user/use-session";
import { getUserIdFromJwt } from "@/features/user/jwt";

type Props = {
  slots: LaundrySlot[];
  selectedFloor: string;
  date: string;
  isPlaceholderData: boolean;
};

export default function SlotList({
  slots,
  selectedFloor,
  date,
  isPlaceholderData,
}: Props) {
  const { token } = useSession();
  const userId = getUserIdFromJwt(token);
  const freeSlotsCount = slots.filter(
    (item) => item.status !== "ACCEPTED",
  ).length;
  return (
    <View
      style={[styles.screen, isPlaceholderData && styles.stale]}
      pointerEvents={isPlaceholderData ? "none" : "auto"}
    >
      <View style={styles.headerContainer}>
        <Text style={styles.header}>Pralnia {selectedFloor}</Text>
        <Text>{formatFreeSlots(freeSlotsCount)}</Text>
      </View>
      <FlatList
        contentContainerStyle={{ gap: 8, paddingBottom: 16 }}
        data={slots}
        keyExtractor={(slot) => String(slot.slotNumber)}
        renderItem={({ item }) => (
          <SlotCard
            slot={item}
            userId={userId}
            date={date}
            roomNumber={selectedFloor}
          />
        )}
        ListEmptyComponent={<Text>Brak terminów do wyświetlenia</Text>}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
  },
  stale: {
    opacity: 0.5,
  },
  headerContainer: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    marginBottom: 8,
  },
  header: {
    fontSize: 16,
    fontWeight: "bold",
  },
});
