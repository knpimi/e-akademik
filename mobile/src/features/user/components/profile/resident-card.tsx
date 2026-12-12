import Card from "@/components/ui/card";
import { StyleSheet, Text, View } from "react-native";
import { Resident } from "../../resident-api";

type Props = {
  resident: Resident;
};

const UNI_LABELS = {
  POLITECHNIKA_KRAKOWSKA: "Politechnika Krakowska",
};

export default function ResidentCard({ resident }: Props) {
  const universityName =
    UNI_LABELS[resident.universityName as keyof typeof UNI_LABELS] ||
    resident.universityName.replace(/_/g, " ");

  return (
    <Card style={styles.card}>
      <View style={styles.row}>
        <View style={styles.avatar}>
          <Text style={styles.avatarText}>
            {resident.name.slice(0, 1).toUpperCase()}
            {resident.surname.slice(0, 1).toUpperCase()}
          </Text>
        </View>
        <View style={styles.textContainer}>
          <Text style={styles.textName}>
            {resident.name} {resident.surname}
          </Text>
          <Text style={styles.text}>{universityName}</Text>
        </View>
      </View>

      <View style={styles.separator} />

      <View style={styles.cardInfo}>
        <View style={styles.rowContainer}>
          <Text style={styles.text}>Akademik</Text>
          <Text style={styles.text}>Numer pokoju</Text>
        </View>

        <View style={styles.rowContainer}>
          <Text style={styles.dormitoryName}>{resident.dormitoryName}</Text>
          <Text style={styles.roomNumber}>{resident.roomNumber}</Text>
        </View>
      </View>
    </Card>
  );
}

const styles = StyleSheet.create({
  card: {
    flexDirection: "column",
    alignItems: "stretch",
    gap: 16,
    backgroundColor: "#445FA5",
  },
  row: {
    flexDirection: "row",
    gap: 20,
    alignItems: "center",
  },
  rowContainer: {
    flexDirection: "row",
    justifyContent: "space-between",
  },
  avatar: {
    width: 60,
    height: 60,
    borderRadius: 30,
    backgroundColor: "#FFFFFF",
    alignItems: "center",
    justifyContent: "center",
  },
  avatarText: {
    fontSize: 20,
    color: "#445FA5",
    fontWeight: "bold",
  },
  textName: {
    fontSize: 22,
    color: "white",
    fontWeight: "bold",
  },
  text: {
    fontSize: 16,
    color: "white",
  },
  textContainer: {
    display: "flex",
    flexDirection: "column",
    gap: 4,
  },
  separator: {
    height: 0.5,
    marginVertical: 8,
    alignSelf: "stretch",
    backgroundColor: "white",
    opacity: 0.5,
  },
  cardInfo: {
    gap: 4,
  },
  roomNumber: {
    fontSize: 30,
    color: "white",
    fontWeight: "bold",
  },
  dormitoryName: {
    fontSize: 20,
    color: "white",
    fontWeight: "bold",
  },
});
