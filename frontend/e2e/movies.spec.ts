import { expect, test } from "@playwright/test";
import { environment } from "../src/environments/environment";
import { loginAsCustomer } from "./support/customer-login";

/**
 * End-to-end scenarios for the Movies feature. They need the real backend and
 * the IMDb sample database (DB/database-schema.sql + DB/data-loading.sql).
 *
 * Known rows used below (from DB/data-loading.sql):
 *   - movie tt0416320  "Match Point", 2005, Woody Allen, 7.7, Romance/Drama/Thriller
 *   - star  nm0000008  "Marlon Brando", born 1924, in "Naqoyqatsi" and "The Score"
 *   - genre 2 "Adult" has exactly 7 movies
 */
const BACKEND = environment.backendBaseUrl;

/** Links on the movie list that open a movie page, one per movie card. */
const MOVIE_LINKS = 'a[href^="/movies/tt"]';

test.beforeEach(({ page }) => loginAsCustomer(page));

test.describe("Movies API is reachable", () => {
  test("GET /genres answers 200 with the 23 genres", async ({ page }) => {
    // page.request shares the cookies of the logged-in page
    const response = await page.request.get(`${BACKEND}/api/v1/movie/genres`);
    expect(response.status(), "genres endpoint status").toBe(200);
    const genres = (await response.json()) as { id: number; text: string }[];
    expect(genres).toHaveLength(23);
    expect(genres).toContainEqual({ id: 1, text: "Action" });
  });

  test("GET /genres answers 401 without a login", async ({ request }) => {
    // the request fixture has no cookies, so there is no customer session
    const response = await request.get(`${BACKEND}/api/v1/movie/genres`);
    expect(response.status(), "genres endpoint status").toBe(401);
    expect(await response.json()).toEqual({ error: "Not authenticated" });
  });
});

test.describe("Browsing movies", () => {
  test("the movie list shows the first page of 25 movies", async ({ page }) => {
    await page.goto("/movies");
    await expect(page.locator(MOVIE_LINKS)).toHaveCount(25);
  });

  test("a genre link shows only the movies of that genre", async ({ page }) => {
    await page.goto("/movies?genre=2&genreText=Adult");
    await expect(page.getByText("Adult").first()).toBeVisible();
    await expect(page.locator(MOVIE_LINKS)).toHaveCount(7);
  });

  test("Next shows the second page with different movies", async ({ page }) => {
    await page.goto("/movies");
    const firstTitle = await page.locator(MOVIE_LINKS).first().innerText();
    await page.getByRole("button", { name: /Next/ }).click();
    await expect(page.getByText(/Page\s*2\s*of/)).toBeVisible();
    await expect(page.locator(MOVIE_LINKS).first()).not.toHaveText(firstTitle);
  });

  test("sorting by rating descending orders the movies by rating", async ({
    page,
  }) => {
    await page.goto("/movies");
    await expect(page.locator(MOVIE_LINKS)).toHaveCount(25);
    await page.locator("select").nth(0).selectOption("rating");
    // wait for the answer of the backend with the new order before reading the list
    const sorted = page.waitForResponse(
      (response) =>
        response.url().includes("/api/v1/movie/search") &&
        (response.request().postData() ?? "").includes('"sortBy":"rating"') &&
        (response.request().postData() ?? "").includes('"sortOrder":"desc"'),
    );
    await page.locator("select").nth(1).selectOption("desc");
    await sorted;
    await expect(async () => {
      // the first <span> after each title holds the rating
      const ratings = (
        await page.locator("h5 + div > span:first-child").allInnerTexts()
      )
        .map((text) => parseFloat(text))
        .filter((rating) => !Number.isNaN(rating));
      expect(
        ratings.length,
        "movies with a rating on the page",
      ).toBeGreaterThan(1);
      expect(ratings).toEqual([...ratings].sort((a, b) => b - a));
    }).toPass();
  });
});

test.describe("Movie page", () => {
  test("shows the details of a movie", async ({ page }) => {
    await page.goto("/movies/tt0416320");
    await expect(
      page.getByRole("heading", { name: "Match Point" }),
    ).toBeVisible();
    await expect(page.getByText("Woody Allen").first()).toBeVisible();
    await expect(page.getByText("2005")).toBeVisible();
    await expect(page.getByText("Romance, Drama, Thriller")).toBeVisible();
    await expect(
      page.getByRole("link", { name: "Scarlett Johansson" }),
    ).toBeVisible();
  });

  test("opens from the movie list", async ({ page }) => {
    await page.goto("/movies");
    await page.locator(MOVIE_LINKS).first().click();
    await expect(page).toHaveURL(/\/movies\/tt\d+$/);
    await expect(page.getByRole("heading").first()).not.toBeEmpty();
  });
});

test.describe("Star page", () => {
  test("shows a star with the filmography", async ({ page }) => {
    await page.goto("/stars/nm0000008");
    await expect(
      page.getByRole("heading", { name: "Marlon Brando" }),
    ).toBeVisible();
    await expect(page.getByText("Born: 1924")).toBeVisible();
    await expect(page.getByRole("link", { name: "Naqoyqatsi" })).toBeVisible();
    await expect(page.getByRole("link", { name: "The Score" })).toBeVisible();
  });
});
