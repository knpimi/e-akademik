import { ToastHost } from "@/components/ui/toast";
import { useSession } from "@/features/user/use-session";
import { Stack } from "expo-router";
import { StyleSheet, View } from "react-native";
import { KeyboardProvider } from "react-native-keyboard-controller";

function RootStack() {
  const { token } = useSession();

  return (
    <Stack
      screenOptions={{
        headerStyle: { backgroundColor: "#0F2744" },
        headerTintColor: "#FFFFFF",
        headerTitleAlign: "center",
        headerTitleStyle: styles.text,
        headerShadowVisible: false,
        contentStyle: { backgroundColor: "#0F2744" },
      }}
    >
      <Stack.Protected guard={!!token}>
        <Stack.Screen name="(tabs)" options={{ headerShown: false }} />
      </Stack.Protected>

      <Stack.Protected guard={!token}>
        <Stack.Screen
          name="login"
          options={{
            headerShown: false,
          }}
        />
      </Stack.Protected>
    </Stack>
  );
}

export default function RootLayout() {
  return (
    <KeyboardProvider>
      <View style={styles.root}>
        <RootStack />
        <ToastHost />
      </View>
    </KeyboardProvider>
  );
}

const styles = StyleSheet.create({
  root: {
    flex: 1,
  },
  text: {
    color: "#FFFFFF",
    fontSize: 20,
    fontWeight: "600",
  },
});
