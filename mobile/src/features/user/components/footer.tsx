import { StyleSheet, Text } from "react-native";

export default function Footer() {
  return (
    <Text style={styles.text}>
      Nie masz konta? Dostęp nadaje administracja akademika.
    </Text>
  );
}

const styles = StyleSheet.create({
  text: {
    color: "#6B7383",
    fontSize: 14,
    fontWeight: "500",
    textAlign: "center",
    marginBottom: 24,
  },
});
