import * as z from "zod/mini";

export const loginSchema = z.object({
  email: z
    .string()
    .check(
      z.trim(),
      z.minLength(1, "Wprowadź email"),
      z.regex(/^[^@\s]+@[^@\s]+\.[^@\s]+$/, "Wprowadź poprawny email"),
    ),
  password: z.string().check(z.minLength(1, "Wprowadź hasło")),
});
