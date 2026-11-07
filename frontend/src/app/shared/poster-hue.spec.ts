import { POSTER_HUE_COUNT, posterHueClass } from "./poster-hue";

describe("posterHueClass", () => {
  it("returns the same class for the same title", () => {
    expect(posterHueClass("Match Point")).toBe(posterHueClass("Match Point"));
  });

  it("returns one of the defined variants", () => {
    const titles = [
      "Match Point",
      "Anything Else",
      "Casablanca Driver",
      "",
      "12 Angry Men",
    ];
    for (const title of titles) {
      const index = Number(posterHueClass(title).replace("poster-hue-", ""));
      expect(index).toBeGreaterThanOrEqual(0);
      expect(index).toBeLessThan(POSTER_HUE_COUNT);
    }
  });
});
