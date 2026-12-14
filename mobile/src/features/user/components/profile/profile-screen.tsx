import { Pressable, StyleSheet, Text, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { useQuery } from "@tanstack/react-query";
import { getResident } from "@/features/user/resident-api";
import ResidentCard from "./resident-card";
import { useSession } from "../../use-session";
import SettingsList from "./settings-list";

type Props = {
  userId: string;
};

export default function ProfileScreen({ userId }: Props) {
  const { signOut } = useSession();

  const handleLogOut = async () => {
    await signOut();
  };

  const {
    data: resident,
    isLoading,
    isError,
  } = useQuery({
    queryKey: ["resident", userId],
    queryFn: () => getResident(userId),
    enabled: !!userId,
  });

  const insets = useSafeAreaInsets();

  if (isLoading) {
    return (
      <View style={[styles.screen, { paddingTop: insets.top + 16 }]}>
        <Text style={styles.header}>Loading...</Text>
      </View>
    );
  }
  if (isError || !resident) {
    return (
      <View style={[styles.screen, { paddingTop: insets.top + 16 }]}>
        <Text style={styles.header}>Error fetching resident data</Text>
      </View>
    );
  }

  return (
    <View style={[styles.screen, { paddingTop: insets.top + 16 }]}>
      <Text style={styles.header}>Profil</Text>
      <ResidentCard resident={resident} />

      <SettingsList />

      <Pressable style={styles.button} onPress={handleLogOut}>
        <Text style={styles.buttonText}>Wyloguj się</Text>
      </Pressable>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    gap: 24,
    paddingHorizontal: 24,
  },
  header: {
    fontSize: 32,
    fontWeight: "bold",
    color: "#000000",
  },
  text: {
    fontSize: 20,
    color: "#FFFFFF",
    fontWeight: "bold",
  },
  button: {
    paddingHorizontal: 24,
    paddingVertical: 15,
    backgroundColor: "transparent",
    borderWidth: 1.5,
    borderColor: "#9C4F35",
    borderRadius: 14,
  },
  buttonText: {
    fontSize: 16,
    textAlign: "center",
    color: "#9C4F35",
    fontWeight: "bold",
  },
});
