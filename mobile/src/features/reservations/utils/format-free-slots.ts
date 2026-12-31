export default function formatFreeSlots(count: number): string {
  if (count === 1) return "1 wolny";
  if (count >= 2 && count <= 4) return `${count} wolne`;
  return `${count} wolnych`;
}
