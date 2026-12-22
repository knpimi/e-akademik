import { Image } from "expo-image";
import { StyleSheet, Text, View } from "react-native";
import Animated, { FadeOut } from "react-native-reanimated";

export default function LoadingScreen() {
  return (
    <Animated.View style={styles.screen} exiting={FadeOut.duration(1000)}>
      <Image
        source={require("../../assets/images/dormitory-placeholder.webp")}
        style={styles.layer}
        contentPosition={{ left: "25%" }}
      />
      <View style={[styles.layer, styles.overlay]} />
      <View style={styles.brand}>
        <Text style={styles.logo}>eAkademik</Text>
        <View style={styles.dimension}>
          <View style={styles.tick} />
          <View style={[styles.arrow, styles.arrowLeft]} />
          <View style={styles.line} />
          <View style={[styles.arrow, styles.arrowRight]} />
          <View style={styles.tick} />
        </View>
      </View>
    </Animated.View>
  );
}

const styles = StyleSheet.create({
  screen: {
    position: "absolute",
    inset: 0,
    justifyContent: "flex-end",
    paddingHorizontal: 24,
    paddingBottom: 150,
    backgroundColor: "#1B3A6B",
  },
  logo: {
    color: "white",
    fontSize: 42,
    fontWeight: "bold",
  },
  layer: {
    position: "absolute",
    inset: 0,
    bottom: 100,
  },
  overlay: {
    backgroundImage:
      "linear-gradient(to bottom, rgba(27, 58, 107, 0) 55%, rgba(27, 58, 107, 1) 100%)",
  },
  brand: {
    alignSelf: "flex-start",
  },
  dimension: {
    flexDirection: "row",
    alignItems: "center",
    marginTop: 8,
  },
  tick: {
    width: 1,
    height: 12,
    backgroundColor: "white",
  },
  line: {
    flex: 1,
    height: 1,
    backgroundColor: "white",
  },
  arrow: {
    width: 6,
    height: 6,
    borderColor: "white",
    transform: [{ rotate: "45deg" }],
  },
  arrowLeft: {
    borderLeftWidth: 1,
    borderBottomWidth: 1,
    marginLeft: 2,
    marginRight: -6,
  },
  arrowRight: {
    borderTopWidth: 1,
    borderRightWidth: 1,
    marginLeft: -6,
    marginRight: 2,
  },
});
