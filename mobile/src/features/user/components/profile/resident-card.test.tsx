import { render, screen } from "@testing-library/react-native";
import { Resident } from "../../resident-api";
import ResidentCard from "./resident-card";

function resident(overrides: Partial<Resident> = {}): Resident {
  return {
    id: "1",
    name: "Anna",
    surname: "Kowalska",
    universityName: "POLITECHNIKA_KRAKOWSKA",
    dormitoryName: "Bartek",
    roomNumber: 12,
    ...overrides,
  };
}

test("shows initials, the known university name, and the room", async () => {
  await render(<ResidentCard resident={resident()} />);

  expect(screen.getByText("AK")).toBeTruthy();
  expect(screen.getByText("Anna Kowalska")).toBeTruthy();
  expect(screen.getByText("Politechnika Krakowska")).toBeTruthy();
  expect(screen.getByText("Bartek")).toBeTruthy();
  expect(screen.getByText("12")).toBeTruthy();
});

test("turns unknown university codes into words", async () => {
  await render(
    <ResidentCard
      resident={resident({ universityName: "AKADEMIA_GORNICZO_HUTNICZA" })}
    />,
  );

  expect(screen.getByText("AKADEMIA GORNICZO HUTNICZA")).toBeTruthy();
});
