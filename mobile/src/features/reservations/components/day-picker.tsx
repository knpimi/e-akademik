import { Pressable, StyleSheet, Text, View } from "react-native";
import getWeekDays from "../utils/get-week-days";

const LABELS = ["Nd", "Pn", "Wt", "Śr", "Cz", "Pt", "So"];

const HIT_SLOP = { top: 12, bottom: 12, left: 12, right: 12 };

type Props = {
  selectedDay: Date;
  onSelectDay: (day: Date) => void;
};

export default function DayPicker({ selectedDay, onSelectDay }: Props) {
  const weekDays = getWeekDays();

  return (
    <View style={styles.dayRow}>
      {weekDays.map((day) => {
        const isSelected = selectedDay.toDateString() === day.toDateString();

        return (
          <Pressable
            key={day.toDateString()}
            onPress={() => onSelectDay(day)}
            hitSlop={HIT_SLOP}
            style={styles.dayCard}
          >
            <Text
              style={[styles.dayLabel, isSelected && styles.dayLabelSelected]}
            >
              {LABELS[day.getDay()]}
            </Text>
            <Text style={[styles.day, isSelected && styles.selected]}>
              {day.getDate()}
            </Text>
          </Pressable>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  dayRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    paddingTop: 4,
    paddingBottom: 16,
    borderBottomWidth: 1.5,
    borderBottomColor: "#E5E7EB",
  },
  dayCard: {
    alignItems: "center",
    justifyContent: "center",
    gap: 4,
  },
  dayLabel: {
    fontSize: 14,
    fontWeight: "400",
    color: "#6B7383",
  },
  day: {
    fontSize: 18,
    fontWeight: "600",
    color: "#111827",
  },
  dayLabelSelected: {
    color: "#445FA5",
    fontWeight: "600",
  },
  selected: {
    color: "#445FA5",
  },
});
