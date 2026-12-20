import { router } from "expo-router";
import { Pressable, StyleSheet, Text, View } from "react-native";

export default function WrongRole() {
  return (
    <View style={styles.screen}>
      <Text style={styles.title}>Aplikacja tylko dla mieszkańców</Text>
      <Text style={styles.body}>
        Konta pracowników nie są obsługiwane w aplikacji mobilnej. Zaloguj się
        w panelu webowym.
      </Text>

      <Pressable
        onPress={() => router.replace("/login")}
        style={({ pressed }) => [styles.button, pressed && styles.buttonPressed]}
      >
        <Text style={styles.buttonText}>Wróć do logowania</Text>
      </Pressable>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    justifyContent: "center",
    alignItems: "center",
    padding: 24,
    gap: 12,
    backgroundColor: "white",
  },
  title: {
    color: "black",
    fontSize: 22,
    fontWeight: "bold",
    textAlign: "center",
  },
  body: {
    color: "#6B7383",
    fontSize: 14,
    fontWeight: "500",
    textAlign: "center",
  },
  button: {
    backgroundColor: "#208AEF",
    paddingHorizontal: 24,
    paddingVertical: 16,
    borderRadius: 12,
    marginTop: 12,
  },
  buttonPressed: { backgroundColor: "#176FB8" },
  buttonText: { color: "white", fontWeight: "600", fontSize: 16 },
});
