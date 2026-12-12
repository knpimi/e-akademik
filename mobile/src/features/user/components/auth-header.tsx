import { StyleSheet, Text, View } from "react-native";

export default function AuthHeader() {
  return (
    <View style={styles.screen}>
      <Text style={styles.title}>eAkademik</Text>
      <Text style={styles.subtitle}>Zaloguj się</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    paddingVertical: 20,
  },
  title: {
    color: "#2F5FAE",
    fontSize: 14,
    fontWeight: "bold",
    paddingVertical: 8,
  },
  subtitle: {
    color: "black",
    fontSize: 30,
    fontWeight: "bold",
  },
});
