import { Modal, Pressable, StyleSheet, Text, View } from "react-native";

type Props = {
  isVisible: boolean;
  title: string;
  description: string;
  buttonText: string;
  dismissText?: string;
  onConfirm: () => void;
  onCancel: () => void;
};

export default function ConfirmDialog({
  isVisible,
  title,
  description,
  buttonText,
  dismissText = "Anuluj",
  onCancel,
  onConfirm,
}: Props) {
  return (
    <Modal
      visible={isVisible}
      transparent
      animationType="fade"
      onRequestClose={() => onCancel()}
    >
      <View style={styles.backdrop}>
        <View style={styles.box}>
          <Text style={styles.title}>{title}</Text>
          <Text style={styles.description}>{description}</Text>
          <View style={styles.buttons}>
            <Pressable
              accessibilityRole="button"
              onPress={onCancel}
              style={[styles.button, styles.cancelButton]}
            >
              <Text style={[styles.buttonText, styles.cancelText]}>
                {dismissText}
              </Text>
            </Pressable>
            <Pressable
              accessibilityRole="button"
              onPress={onConfirm}
              style={[styles.button, styles.confirmButton]}
            >
              <Text style={[styles.buttonText, styles.confirmText]}>
                {buttonText}
              </Text>
            </Pressable>
          </View>
        </View>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  backdrop: {
    flex: 1,
    backgroundColor: "rgba(0, 0, 0, 0.4)",
    alignItems: "center",
    justifyContent: "center",
    paddingHorizontal: 24,
  },
  box: {
    width: "100%",
    maxWidth: 400,
    borderRadius: 16,
    padding: 24,
    backgroundColor: "white",
  },
  title: {
    fontSize: 18,
    lineHeight: 22,
    includeFontPadding: false,
    fontWeight: "bold",
    color: "#111827",
  },
  description: {
    marginTop: 8,
    fontSize: 14,
    lineHeight: 20,
    includeFontPadding: false,
    color: "#6B7383",
  },
  buttons: {
    flexDirection: "row",
    gap: 12,
    marginTop: 24,
  },
  button: {
    flex: 1,
    alignItems: "center",
    justifyContent: "center",
    paddingVertical: 12,
    paddingHorizontal: 8,
    borderRadius: 12,
  },
  cancelButton: {
    backgroundColor: "#F3F5F8",
  },
  confirmButton: {
    backgroundColor: "#445FA5",
  },
  buttonText: {
    fontSize: 14,
    fontWeight: "600",
  },
  cancelText: {
    color: "#6B7383",
  },
  confirmText: {
    color: "white",
  },
});
