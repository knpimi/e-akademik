import { useState } from "react";
import type { FormEvent } from "react";
import { Navigate, useLocation, useNavigate } from "react-router";
import { ApiError } from "../api/auth";
import { useAuth } from "../auth/auth-context";

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

const inputClass =
  "mb-5 h-[52px] w-full rounded-xl border border-[#d9dbe0] bg-white px-4 text-base text-[#20262e] placeholder:text-[#a3a8b3] focus:border-[#20262e] focus:outline-none focus:ring-[3px] focus:ring-[#20262e]/10";

const labelClass = "mb-2 block text-sm font-semibold text-[#313846]";

function errorMessage(err: unknown): string {
  if (err instanceof ApiError) {
    if (err.status === 401) return "Nieprawidłowy adres e-mail lub hasło.";
    if (err.status === 403)
      return "To konto nie ma dostępu do panelu administracyjnego.";
    if (err.status === 0) return err.message;
  }
  return "Coś poszło nie tak. Spróbuj ponownie później.";
}

export default function LoginPage() {
  const { user, signIn } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from =
    (location.state as { from?: { pathname: string } } | null)?.from
      ?.pathname ?? "/";

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  if (user) return <Navigate to={from} replace />;

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    const trimmed = email.trim();
    if (!EMAIL_RE.test(trimmed) || password.length < 6) {
      setError("Podaj poprawny adres e-mail i hasło (min. 6 znaków).");
      return;
    }
    setError(null);
    setSubmitting(true);
    try {
      await signIn(trimmed, password);
      navigate(from, { replace: true });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="flex min-h-screen items-center justify-center bg-[#f7f7f5] p-6 text-[#20262e]">
      <form
        onSubmit={onSubmit}
        noValidate
        className="w-full max-w-[480px] rounded-[20px] border border-[#e6e6e3] bg-white p-10"
      >
        <div className="mb-10 flex items-center gap-3">
          <span
            aria-hidden="true"
            className="grid size-[46px] place-items-center rounded-xl bg-[#20262e] text-white"
          >
            <svg
              width="22"
              height="22"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <rect x="5" y="8" width="14" height="13" rx="4" />
              <path d="M9 8V5.5A1.5 1.5 0 0 1 10.5 4h3A1.5 1.5 0 0 1 15 5.5V8" />
            </svg>
          </span>
          <span className="text-[1.05rem] font-bold">e-Akademik</span>
        </div>

        <h1 className="mb-2 text-[1.9rem] font-bold tracking-tight">
          Zaloguj się
        </h1>
        <p className="mb-8 text-[#7b8190]">
          Panel administracyjny dla personelu akademików.
        </p>

        <label htmlFor="email" className={labelClass}>
          Adres e-mail
        </label>
        <input
          id="email"
          type="email"
          autoComplete="username"
          placeholder="imie.nazwisko@uczelnia.pl"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          className={inputClass}
        />

        <label htmlFor="password" className={labelClass}>
          Hasło
        </label>
        <input
          id="password"
          type="password"
          autoComplete="current-password"
          placeholder="Wpisz hasło"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          className={inputClass}
        />

        {error && (
          <p role="alert" className="-mt-1 mb-4 text-[0.92rem] text-[#a8412a]">
            {error}
          </p>
        )}

        <button
          type="submit"
          disabled={submitting}
          className="h-[52px] w-full cursor-pointer rounded-xl bg-[#20262e] text-base font-semibold text-white hover:bg-[#333b46] disabled:cursor-default disabled:opacity-60"
        >
          {submitting ? "Logowanie…" : "Zaloguj się"}
        </button>

        <p className="mt-6 text-center text-sm text-[#8b909c]">
          Problem z dostępem? Skontaktuj się z administratorem systemu.
        </p>
      </form>
    </main>
  );
}
