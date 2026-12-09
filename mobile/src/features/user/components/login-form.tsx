import { useState } from "react";
import { Pressable, StyleSheet, Text, TextInput, View } from "react-native";
import { login } from "@/features/user/user-api";
import { loginSchema } from "../user-schema";
import { z } from "zod/mini";
import { useSession } from "../use-session";

const messages = {
  bad_credentials: "Zły email lub hasło",
  network: "Nie można połączyć się z serwerem",
  no_token: "Nie można zalogować się",
  other: "Nie można zalogować się",
} as const;

export function LoginForm() {
  const { signIn } = useSession();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [fieldsErrors, setFieldsErrors] = useState<{
    email?: string;
    password?: string;
  }>({});
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);

  const clearErrors = () => {
    setFieldsErrors({});
    setError("");
  };

  const onLogin = async () => {
    if (pending) return;
    const parsed = loginSchema.safeParse({ email, password });
    if (!parsed.success) {
      const flat = z.flattenError(parsed.error);
      setFieldsErrors({
        email: flat.fieldErrors.email?.[0],
        password: flat.fieldErrors.password?.[0],
      });
      return;
    }

    setPending(true);
    clearErrors();
    try {
      const result = await login(parsed.data.email, parsed.data.password);
      if (!result.ok) {
        setError(messages[result.reason]);
        return;
      }
      await signIn(result.token);
    } catch {
      setError(messages.other);
    } finally {
      setPending(false);
    }
  };

  return (
    <View style={styles.screen}>
      <Text style={styles.label}>Email</Text>
      <TextInput
        value={email}
        onChangeText={(v) => {
          setEmail(v);
          clearErrors();
        }}
        autoCapitalize="none"
        autoComplete="email"
        keyboardType="email-address"
        style={styles.input}
      />

      <Text style={styles.label}>Hasło</Text>
      <TextInput
        value={password}
        onChangeText={(v) => {
          setPassword(v);
          clearErrors();
        }}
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
        {fieldsErrors.email ?? fieldsErrors.password ?? error}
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
