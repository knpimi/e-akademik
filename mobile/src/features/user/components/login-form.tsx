import { Pressable, StyleSheet, Text, TextInput, View } from "react-native";
import { useLoginForm } from "../hooks/use-login-form";

export function LoginForm() {
  const {
    email,
    password,
    pending,
    message,
    onChangeEmail,
    onChangePassword,
    onLogin,
  } = useLoginForm();

  return (
    <View style={styles.screen}>
      <Text style={styles.label}>Email</Text>
      <TextInput
        value={email}
        onChangeText={onChangeEmail}
        autoCapitalize="none"
        autoComplete="email"
        keyboardType="email-address"
        style={styles.input}
      />

      <Text style={styles.label}>Hasło</Text>
      <TextInput
        value={password}
        onChangeText={onChangePassword}
        autoComplete="current-password"
        secureTextEntry
        style={styles.input}
      />

      <Pressable
        disabled={pending}
        onPress={onLogin}
        style={({ pressed }) => [
          styles.button,
          pressed && styles.buttonPressed,
          pending && styles.buttonDisabled,
        ]}
      >
        <Text style={styles.buttonText}>
          {pending ? "Logowanie..." : "Zaloguj się"}
        </Text>
      </Pressable>

      <Text style={styles.error} accessibilityRole="alert">
        {message}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    justifyContent: "center",
    gap: 12,
  },
  label: {
    color: "#6B7383",
    fontSize: 14,
    fontWeight: "500",
  },
  input: {
    color: "black",
    borderColor: "#6B7383",
    borderWidth: 1,
    padding: 14,
    borderRadius: 10,
  },

  button: {
    backgroundColor: "#208AEF",
    paddingHorizontal: 16,
    paddingVertical: 20,
    borderRadius: 12,
    marginTop: 12,
  },
  buttonPressed: {
    backgroundColor: "#176FB8",
  },
  buttonDisabled: {
    opacity: 0.7,
  },
  buttonText: {
    color: "white",
    textAlign: "center",
    fontWeight: "600",
    fontSize: 16,
  },
  error: {
    color: "#E51E1E",
    textAlign: "center",
    minHeight: 20,
  },
});
