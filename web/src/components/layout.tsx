import { NavLink, Outlet } from "react-router";

export default function Layout() {
  return (
    <div className="min-h-screen">
      <nav className="flex gap-4 border-b p-4">
        <NavLink to="/">Dashboard</NavLink>
      </nav>
      <main className="p-4">
        <Outlet />
      </main>
    </div>
  );
}
