import { ToastHost } from "@/components/ui/toast";
import { useSession } from "@/features/user/use-session";
import { Stack } from "expo-router";
import { AppQueryClientProvider } from "@/lib/query-client-provider";
import { StyleSheet, View } from "react-native";
import { KeyboardProvider } from "react-native-keyboard-controller";
import LoadingScreen from "@/components/loading-screen";
import { useEffect, useState } from "react";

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

      <Stack.Screen
        name="wrong-role"
        options={{
          headerShown: false,
        }}
      />
    </Stack>
  );
}

export default function RootLayout() {
  const { token } = useSession();
  const [loading, setLoading] = useState(!token);

  useEffect(() => {
    const timer = setTimeout(() => {
      setLoading(false);
    }, 1000);

    return () => clearTimeout(timer);
  }, []);

  return (
    <AppQueryClientProvider>
      <KeyboardProvider>
        <View style={styles.root}>
          <RootStack />
          <ToastHost />
          {loading && <LoadingScreen />}
        </View>
      </KeyboardProvider>
    </AppQueryClientProvider>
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
