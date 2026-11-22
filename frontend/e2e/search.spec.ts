import { expect, test } from "@playwright/test";
import { loginAsCustomer } from "./support/customer-login";

/**
 * End-to-end scenarios for searching movies from the home page: advanced
 * search form, full text search and autocomplete. They need the real backend
 * and the IMDb sample database.
 *
 * Known rows (from DB/data-loading.sql): two movies called "Match Point"
 * (tt0416320 and tt0495621), "Casablanca Driver" (tt0381077), no "Inception".
 */
const MOVIE_LINKS = 'a[href^="/movies/tt"]';

test.beforeEach(({ page }) => loginAsCustomer(page));

test.describe("Advanced search form", () => {
  test("searching by title shows the matching movies on the movie list", async ({
    page,
  }) => {
    await page.goto("/home");
    await page.locator("#title").fill("Match Point");
    await page
      .getByRole("button", { name: "Search", exact: true })
      .last()
      .click();
    await expect(page).toHaveURL(/\/movies/);
    await expect(page.locator(MOVIE_LINKS)).toHaveCount(2);
    await expect(page.getByText("Match Point").first()).toBeVisible();
  });

  test("searching by director shows the 4 movies of Woody Allen", async ({
    page,
  }) => {
    await page.goto("/home");
    await page.locator("#director").fill("Woody Allen");
    await page
      .getByRole("button", { name: "Search", exact: true })
      .last()
      .click();
    await expect(page).toHaveURL(/\/movies/);
    await expect(page.locator(MOVIE_LINKS)).toHaveCount(4);
  });

  test("a title that is not in the database shows no movie", async ({
    page,
  }) => {
    await page.goto("/home");
    await page.locator("#title").fill("Inception");
    await page
      .getByRole("button", { name: "Search", exact: true })
      .last()
      .click();
    await expect(page).toHaveURL(/\/movies/);
    await expect(page.locator(MOVIE_LINKS)).toHaveCount(0);
  });

  test("Clear empties the form", async ({ page }) => {
    await page.goto("/home");
    await page.locator("#title").fill("Match Point");
    await page.getByRole("button", { name: "Clear" }).click();
    await expect(page.locator("#title")).toHaveValue("");
  });
});

test.describe("Full text search", () => {
  test("searching 'match point' shows both Match Point movies", async ({
    page,
  }) => {
    await page.goto("/home");
    await page.getByPlaceholder("Search movies...").fill("match point");
    await page.getByPlaceholder("Search movies...").press("Enter");
    await expect(page).toHaveURL(/\/movies/);
    await expect(page.getByText("Match Point").first()).toBeVisible();
    await expect(page.locator(MOVIE_LINKS)).toHaveCount(2);
  });
});

test.describe("Autocomplete", () => {
  test("typing 3 letters suggests matching titles", async ({ page }) => {
    await page.goto("/home");
    await page.getByPlaceholder("Search movies...").pressSequentially("casabl");
    await expect(page.getByText("Casablanca Driver")).toBeVisible();
  });

  test("clicking a suggestion opens that movie", async ({ page }) => {
    await page.goto("/home");
    await page.getByPlaceholder("Search movies...").pressSequentially("casabl");
    await page.getByText("Casablanca Driver").click();
    await expect(page).toHaveURL(/\/movies\/tt0381077/);
  });

  test("typing only 2 letters shows no suggestions", async ({ page }) => {
    await page.goto("/home");
    await page.getByPlaceholder("Search movies...").pressSequentially("ca");
    await page.waitForTimeout(1000);
    await expect(page.getByText("Casablanca Driver")).toHaveCount(0);
  });
});
