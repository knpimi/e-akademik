import { Route, Routes } from "react-router";
import Layout from "./components/layout";
import ProtectedRoute from "./auth/protected-route";
import NotFoundPage from "./pages/not-found-page";
import DashboardPage from "./pages/dashboard-page";
import LoginPage from "./pages/login-page";

function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />

      <Route element={<ProtectedRoute />}>
        <Route element={<Layout />}>
          <Route index element={<DashboardPage />} />
        </Route>
      </Route>

      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}

export default App;
