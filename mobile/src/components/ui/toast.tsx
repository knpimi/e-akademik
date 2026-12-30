import { useContext } from "react";
import { Pressable, StyleSheet, Text, View } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import Toast, { type ToastConfigParams } from "react-native-toast-message";
import { SafeAreaInsetsContext } from "react-native-safe-area-context";

type ToastType = "error" | "success";

export function showToast(message: string, type: ToastType = "error") {
  Toast.show({
    type,
    text1: message,
  });
}

export function hideToast() {
  Toast.hide();
}

function ErrorToast({ text1, hide }: ToastConfigParams<unknown>) {
  return (
    <Pressable
      accessibilityRole="alert"
      onPress={() => hide()}
      style={styles.toast}
    >
      <Ionicons name="alert-circle" size={22} color="#E51E1E" />
      <Text style={styles.text}>{text1}</Text>
    </Pressable>
  );
}

function SuccessToast({ text1, hide }: ToastConfigParams<unknown>) {
  return (
    <Pressable
      accessibilityRole="alert"
      onPress={() => hide()}
      style={[styles.toast, styles.toastSuccess]}
    >
      <Ionicons name="checkmark-circle" size={22} color="#16A34A" />
      <Text style={styles.text}>{text1}</Text>
    </Pressable>
  );
}

const config = {
  error: ErrorToast,
  success: SuccessToast,
};

export function ToastHost() {
  const insets = useContext(SafeAreaInsetsContext);

  return (
    <View pointerEvents="box-none" style={StyleSheet.absoluteFill}>
      <Toast
        config={config}
        position="top"
        topOffset={(insets?.top ?? 0) + 16}
        keyboardOffset={16}
        visibilityTime={4000}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  toast: {
    width: "92%",
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    backgroundColor: "#FFFFFF",
    borderRadius: 12,
    borderWidth: 1,
    borderColor: "#F3D0D0",
    paddingVertical: 14,
    paddingHorizontal: 14,
    shadowColor: "#0F2744",
    shadowOffset: { width: 0, height: 8 },
    shadowOpacity: 0.12,
    shadowRadius: 16,
    elevation: 6,
  },
  toastSuccess: {
    borderColor: "#BBE5C8",
  },
  text: {
    flex: 1,
    color: "#0F2744",
    fontSize: 15,
    fontWeight: "600",
  },
});
