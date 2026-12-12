import { useSession } from "@/features/user/use-session";
import { Stack } from "expo-router";
import { StyleSheet } from "react-native";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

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
          name="welcome"
          options={{
            headerShown: false,
            title: "e-akademik",
          }}
        />

        <Stack.Screen
          name="login"
          options={{
            title: "Log in",
            headerTransparent: true,
            headerStyle: { backgroundColor: "transparent" },
            headerBackButtonDisplayMode: "minimal",
          }}
        />
      </Stack.Protected>
    </Stack>
  );
}

const queryClient = new QueryClient();

export default function RootLayout() {
  return (
    <QueryClientProvider client={queryClient}>
      <RootStack />
    </QueryClientProvider>
  );
}

const styles = StyleSheet.create({
  text: {
    color: "#FFFFFF",
    fontSize: 20,
    fontWeight: "600",
  },
});
