export default function getWeekDays() {
  const today = new Date();
  const result = [];

  for (let i = 0; i < 7; i++) {
    const d = new Date(today);
    d.setDate(today.getDate() + i);
    result.push(d);
  }

  return result;
}
