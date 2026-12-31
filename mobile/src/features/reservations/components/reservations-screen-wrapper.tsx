import { useState } from "react";
import { StyleSheet, Text, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { getReservations } from "../laundry-api";
import formatDate from "../utils/format-date";
import ReservationsScreen from "./reservations-screen";
import { useIsFocused } from "expo-router";

export default function ReservationsScreenWrapper() {
  const [selectedDay, setSelectedDay] = useState(() => new Date());
  const insets = useSafeAreaInsets();
  const isFocused = useIsFocused();

  const formattedDate = formatDate(selectedDay);

  const { data, isLoading, isPlaceholderData } = useQuery({
    queryKey: ["reservations", "laundry", formattedDate],
    queryFn: () => getReservations(formattedDate),
    placeholderData: keepPreviousData,
    refetchInterval: 15_000,
    subscribed: isFocused,
  });

  if (isLoading) {
    return (
      <View style={[styles.screen, { paddingTop: insets.top + 16 }]}>
        <Text>Ładowanie...</Text>
      </View>
    );
  }

  if (!data) {
    return (
      <View style={[styles.screen, { paddingTop: insets.top + 16 }]}>
        <Text>Nie udało się pobrać rezerwacji</Text>
      </View>
    );
  }

  return (
    <ReservationsScreen
      rooms={data.rooms}
      selectedDay={selectedDay}
      onSelectDay={setSelectedDay}
      isPlaceholderData={isPlaceholderData}
    />
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    paddingHorizontal: 24,
  },
});
