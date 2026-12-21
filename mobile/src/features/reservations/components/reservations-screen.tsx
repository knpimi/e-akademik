import { StyleSheet, Text, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import type { LaundryRoomsResponse } from "../types";
import DayPicker from "./day-picker";
import FloorPicker from "./floor-picker";
import { useState } from "react";

type Props = {
  rooms: LaundryRoomsResponse["rooms"];
  selectedDay: Date;
  onSelectDay: (day: Date) => void;
};

export default function ReservationsScreen({
  rooms,
  selectedDay,
  onSelectDay,
}: Props) {
  const insets = useSafeAreaInsets();
  const roomNumbers = Object.keys(rooms).sort((a, b) => Number(a) - Number(b));

  const [selectedFloor, setSelectedFloor] = useState(roomNumbers[0]);

  return (
    <View style={[styles.screen, { paddingTop: insets.top + 16 }]}>
      <Text style={styles.header}>Rezerwacje</Text>
      <DayPicker selectedDay={selectedDay} onSelectDay={onSelectDay} />
      <FloorPicker
        roomNumbers={roomNumbers}
        selectedFloor={selectedFloor}
        setSelectedFloor={setSelectedFloor}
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
