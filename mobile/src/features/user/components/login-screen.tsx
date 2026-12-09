import {
  KeyboardAvoidingView,
  Platform,
  ScrollView,
  StyleSheet,
} from "react-native";
import Sheet from "@/components/ui/sheet";
import { LoginForm } from "./login-form";
import BackgroundImage from "./background-image";
import AuthHeader from "./auth-header";
import Footer from "./footer";
import { useKeyboardVisible } from "@/features/user/hooks/use-keyboard-visible";

export default function LoginScreen() {
  const keyboardVisible = useKeyboardVisible();

  return (
    <KeyboardAvoidingView
      style={styles.screen}
      behavior={Platform.OS === "ios" ? "padding" : undefined}
    >
      <ScrollView
        contentContainerStyle={styles.content}
        keyboardShouldPersistTaps="handled"
        keyboardDismissMode="on-drag"
        bounces={false}
      >
        <BackgroundImage compact={keyboardVisible} />
        <Sheet keyboardVisible={keyboardVisible}>
          <AuthHeader />
          <LoginForm />
          <Footer />
        </Sheet>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: "white" },
  content: { flexGrow: 1 },
});
