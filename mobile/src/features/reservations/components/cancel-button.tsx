import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Pressable, StyleSheet, Text } from "react-native";
import { cancelReservation } from "../laundry-api";
import { showToast } from "@/components/ui/toast";
import { useState } from "react";
import ConfirmDialog from "@/components/ui/confirm-dialog";

type Props = {
  date: string;
  roomNumber: string;
  slotNumber: number;
  isAccepted: boolean;
};

export default function CancelButton({
  date,
  roomNumber,
  slotNumber,
  isAccepted,
}: Props) {
  const queryClient = useQueryClient();
  const [isOpen, setIsOpen] = useState(false);
  const { mutate, isPending } = useMutation({
    mutationFn: () => cancelReservation({ date, roomNumber, slotNumber }),
    onSuccess: () => showToast("Rezerwacja anulowana", "success"),
    onError: () => showToast("Nie udało się anulować rezerwacji"),
    onSettled: () =>
      queryClient.invalidateQueries({ queryKey: ["reservations", "laundry"] }),
  });

  return (
    <>
      <Pressable
        disabled={isPending}
        onPress={() => setIsOpen(true)}
        style={[styles.button, isAccepted && styles.buttonAccepted]}
      >
        <Text style={[styles.text, isAccepted && styles.textAccepted]}>Anuluj</Text>
      </Pressable>

      <ConfirmDialog
        isVisible={isOpen}
        buttonText="Tak, anuluj"
        dismissText="Wróć"
        description={
          isAccepted
            ? "Stracisz przyznany termin i może go zająć ktoś inny."
            : "Twoja prośba o ten termin zostanie wycofana."
        }
        onCancel={() => setIsOpen(false)}
        onConfirm={() => {
          mutate();
          setIsOpen(false);
        }}
        title="Czy chcesz anulować rezerwację?"
      />
    </>
  );
}

const styles = StyleSheet.create({
  button: {
    borderRadius: 12,
    backgroundColor: "#F3F5F8",
    paddingVertical: 10,
    paddingHorizontal: 16,
    alignItems: "center",
  },
  buttonAccepted: {
    backgroundColor: "rgba(255, 255, 255, 0.2)",
  },
  text: {
    color: "#6B7383",
    fontSize: 14,
    fontWeight: "600",
  },
  textAccepted: {
    color: "white",
  },
});
