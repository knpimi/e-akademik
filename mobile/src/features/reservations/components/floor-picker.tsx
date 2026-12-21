import { Pressable, StyleSheet, Text, View } from "react-native";

type Props = {
  roomNumbers: string[];
  selectedFloor: string;
  setSelectedFloor: (v: string) => void;
};

export default function FloorPicker({
  roomNumbers,
  selectedFloor,
  setSelectedFloor,
}: Props) {
  return (
    <View>
      <Text style={styles.header}>Piętro</Text>
      <View style={styles.floorRow}>
        {roomNumbers.map((roomNumber) => {
          const floor = Math.floor(Number(roomNumber) / 100);
          const isSelected = roomNumber === selectedFloor;
          return (
            <Pressable
              onPress={() => setSelectedFloor(roomNumber)}
              key={roomNumber}
              style={[styles.floorCard, isSelected && styles.floorCardSelected]}
            >
              <Text style={[styles.floorText, isSelected && styles.selected]}>
                {floor}
              </Text>
              <Text
                style={[styles.roomNumberText, isSelected && styles.selected]}
              >
                {roomNumber}
              </Text>
            </Pressable>
          );
        })}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  header: {
    fontSize: 13,
    color: "#6B7383",
    marginBottom: 8,
  },
  floorRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    gap: 8,
  },
  floorCard: {
    flex: 1,
    paddingVertical: 12,
    backgroundColor: "white",
    borderRadius: 12,
    borderWidth: 1,
    justifyContent: "center",
    borderColor: "#E5E7EB",
    alignItems: "center",
  },
  floorCardSelected: {
    backgroundColor: "#445FA5",
  },
  selected: {
    color: "white",
  },
  roomNumberText: {
    color: "#6B7383",
    lineHeight: 13,
    fontSize: 11,
  },
  floorText: {
    fontSize: 18,
  },
});
