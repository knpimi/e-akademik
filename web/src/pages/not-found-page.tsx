import { Link } from "react-router";

export default function NotFoundPage() {
  return (
    <div className="p-8">
      <h1 className="text-2xl font-semibold">404 - nie ma takiej strony</h1>
      <Link to="/">Wróć na start</Link>
    </div>
  );
}
