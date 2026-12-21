import { StyleSheet, Text, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import DayPicker from "./day-picker";
import { useState } from "react";

export default function ReservationsScreen() {
  const [selectedDay, setSelectedDay] = useState(new Date());
  const insets = useSafeAreaInsets();

  return (
    <View style={[styles.screen, { paddingTop: insets.top + 16 }]}>
      <Text style={styles.header}>Rezerwacje</Text>
      <DayPicker selectedDay={selectedDay} onSelectDay={setSelectedDay} />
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
