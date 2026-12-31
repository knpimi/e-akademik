import formatFreeSlots from "./format-free-slots";

test.each([
  [0, "0 wolnych"],
  [1, "1 wolny"],
  [2, "2 wolne"],
  [4, "4 wolne"],
  [5, "5 wolnych"],
  [8, "8 wolnych"],
])("formats %i as %s", (count, expected) => {
  expect(formatFreeSlots(count)).toBe(expected);
});
