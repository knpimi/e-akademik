import { useState } from "react";
import { z } from "zod/mini";
import { hideToast, showToast } from "@/components/ui/toast";
import { login } from "@/features/user/user-api";
import { loginSchema } from "../user-schema";
import { useSession } from "../use-session";
import { getRoleFromJwt } from "../jwt";
import { router } from "expo-router";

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
  const [pending, setPending] = useState(false);

  const onChangeEmail = (value: string) => {
    setEmail(value);
    hideToast();
  };

  const onChangePassword = (value: string) => {
    setPassword(value);
    hideToast();
  };

  const onLogin = async () => {
    if (pending) return;
    const parsed = loginSchema.safeParse({ email, password });
    if (!parsed.success) {
      const flat = z.flattenError(parsed.error);
      const message =
        flat.fieldErrors.email?.[0] ?? flat.fieldErrors.password?.[0];
      if (message) showToast(message);
      return;
    }

    setPending(true);
    hideToast();
    try {
      const result = await login(parsed.data.email, parsed.data.password);
      if (!result.ok) {
        showToast(messages[result.reason]);
        return;
      }
      if (getRoleFromJwt(result.token) !== "RESIDENT") {
        router.replace("/wrong-role");
        return;
      }
      await signIn(result.token);
    } catch {
      showToast(messages.other);
    } finally {
      setPending(false);
    }
  };

  return {
    email,
    password,
    pending,
    onChangeEmail,
    onChangePassword,
    onLogin,
  };
}
