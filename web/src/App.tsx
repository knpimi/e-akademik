import { Route, Routes } from "react-router";
import Layout from "./components/layout";
import NotFoundPage from "./pages/not-found-page";
import DashboardPage from "./pages/dashboard-page";

function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<DashboardPage />} />
      </Route>

      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}

export default App;
