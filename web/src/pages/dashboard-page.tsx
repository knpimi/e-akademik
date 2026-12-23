import { useAuth } from "../auth/auth-context";

export default function DashboardPage() {
  const { user, signOut } = useAuth();

  return (
    <div className="dashboard">
      <header>
        <h1>Panel administracji</h1>
        <div className="user-box">
          <span>
            {user?.email} · {user?.role}
          </span>
          <button className="secondary" onClick={signOut}>
            Wyloguj
          </button>
        </div>
      </header>
    </div>
  );
}
