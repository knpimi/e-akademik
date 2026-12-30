import { StyleSheet, Text, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import type { LaundryRoomsResponse } from "../types";
import DayPicker from "./day-picker";
import FloorPicker from "./floor-picker";
import { useState } from "react";
import SlotList from "./slot-list";
import formatDate from "../utils/format-date";

type Props = {
  rooms: LaundryRoomsResponse["rooms"];
  selectedDay: Date;
  onSelectDay: (day: Date) => void;
  isPlaceholderData: boolean;
};

export default function ReservationsScreen({
  rooms,
  selectedDay,
  onSelectDay,
  isPlaceholderData,
}: Props) {
  const insets = useSafeAreaInsets();
  const roomNumbers = Object.keys(rooms).sort((a, b) => Number(a) - Number(b));

  const [pickedFloor, setSelectedFloor] = useState<string>();
  const selectedFloor = pickedFloor ?? roomNumbers[0];

  return (
    <View style={[styles.screen, { paddingTop: insets.top + 16 }]}>
      <Text style={styles.header}>Rezerwacje</Text>
      <DayPicker selectedDay={selectedDay} onSelectDay={onSelectDay} />
      <FloorPicker
        roomNumbers={roomNumbers}
        selectedFloor={selectedFloor}
        setSelectedFloor={setSelectedFloor}
      />
      <SlotList
        slots={rooms[selectedFloor] ?? []}
        selectedFloor={selectedFloor}
        date={formatDate(selectedDay)}
        isPlaceholderData={isPlaceholderData}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    gap: 24,
    paddingHorizontal: 24,
  },
  header: {
    fontSize: 32,
    fontWeight: "bold",
  },
});
