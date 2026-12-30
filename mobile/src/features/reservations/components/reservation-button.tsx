import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Pressable, StyleSheet, Text } from "react-native";
import { reserveSlot } from "../laundry-api";
import { showToast } from "@/components/ui/toast";
import { TimeSlot } from "../types";
import { useState } from "react";
import ConfirmDialog from "@/components/ui/confirm-dialog";

type Props = {
  date: string;
  roomNumber: string;
  slotNumber: number;
  timeSlot: TimeSlot;
};

export default function ReservationButton({
  date,
  roomNumber,
  slotNumber,
  timeSlot,
}: Props) {
  const queryClient = useQueryClient();
  const [isOpen, setIsOpen] = useState(false);

  const { mutate, isPending } = useMutation({
    mutationFn: () => reserveSlot({ date, roomNumber, slotNumber }),
    onSuccess: () => showToast("Wysłano, czeka na akceptację", "success"),
    onError: () => showToast("Nie udało się zarezerwować terminu"),
    onSettled: () =>
      queryClient.invalidateQueries({ queryKey: ["reservations", "laundry"] }),
  });
  return (
    <>
      <Pressable
        disabled={isPending}
        onPress={() => setIsOpen(true)}
        style={styles.reservationButton}
      >
        <Text style={styles.reservationButtonText}>Zarezerwuj</Text>
      </Pressable>

      <ConfirmDialog
        isVisible={isOpen}
        buttonText="Zarezerwuj"
        description="Prośba trafi do akceptacji. Możesz ją później anulować."
        onCancel={() => setIsOpen(false)}
        onConfirm={() => {
          mutate();
          setIsOpen(false);
        }}
        title={`Zarezerwować ${timeSlot.startTime.slice(0, 5)} - ${timeSlot.endTime.slice(0, 5)}?`}
      />
    </>
  );
}

const styles = StyleSheet.create({
  reservationButton: {
    borderRadius: 12,
    backgroundColor: "#EAF0F8",
    paddingVertical: 10,
    paddingHorizontal: 16,
    alignItems: "center",
  },
  reservationButtonText: {
    color: "#445FA5",
    fontSize: 14,
    fontWeight: "600",
  },
});
