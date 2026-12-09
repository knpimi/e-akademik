import { Platform, StyleSheet, View } from "react-native";
import { KeyboardAwareScrollView } from "react-native-keyboard-controller";
import Sheet from "@/components/ui/sheet";
import { LoginForm } from "./login-form";
import BackgroundImage from "./background-image";
import AuthHeader from "./auth-header";
import Footer from "./footer";
import { useKeyboardVisible } from "@/features/user/hooks/use-keyboard-visible";

export default function LoginScreen() {
  const { visible: keyboardVisible, height: keyboardHeight } =
    useKeyboardVisible();

  return (
    <KeyboardAwareScrollView
      style={styles.screen}
      contentContainerStyle={styles.content}
      keyboardShouldPersistTaps="handled"
      keyboardDismissMode="on-drag"
      bottomOffset={16}
      mode="layout"
      enabled={Platform.OS !== "ios"}
    >
      <BackgroundImage compact={keyboardVisible} />
      <Sheet keyboardVisible={keyboardVisible}>
        <AuthHeader />
        <LoginForm />
        <Footer />
      </Sheet>
      {Platform.OS === "ios" ? <View style={{ height: keyboardHeight }} /> : null}
    </KeyboardAwareScrollView>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: "white" },
  content: { flexGrow: 1 },
});
