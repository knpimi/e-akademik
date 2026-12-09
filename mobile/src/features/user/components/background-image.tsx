import { StyleSheet, Text, View } from "react-native";

type Props = {
  compact?: boolean;
};

export default function BackgroundImage({ compact }: Props) {
  return (
    <View style={[styles.container, compact ? styles.compact : styles.full]}>
      <Text style={styles.text}>Image placeholder</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    alignItems: "center",
    justifyContent: "center",
    overflow: "hidden",
    backgroundColor: "#2F5FAE",
    paddingBottom: 24,
  },
  full: { flex: 1, minHeight: 160 },
  compact: { flex: 1, minHeight: 72 },
  text: { color: "white", fontSize: 22, fontWeight: "700" },
  image: { width: "100%", height: "100%" },
});
