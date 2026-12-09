import { useState } from "react";
import { z } from "zod/mini";
import { login } from "@/features/user/user-api";
import { loginSchema } from "../user-schema";
import { useSession } from "../use-session";

const messages = {
  bad_credentials: "Zły email lub hasło",
  network: "Nie można połączyć się z serwerem",
  no_token: "Nie można zalogować się",
  other: "Nie można zalogować się",
} as const;

export function useLoginForm() {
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

  const onChangeEmail = (value: string) => {
    setEmail(value);
    clearErrors();
  };

  const onChangePassword = (value: string) => {
    setPassword(value);
    clearErrors();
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

  return {
    email,
    password,
    pending,
    message: fieldsErrors.email ?? fieldsErrors.password ?? error,
    onChangeEmail,
    onChangePassword,
    onLogin,
  };
}
