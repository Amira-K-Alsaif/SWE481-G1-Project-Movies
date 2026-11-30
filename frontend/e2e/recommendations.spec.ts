import { expect, test } from "@playwright/test";
import { environment } from "../src/environments/environment";
import { loginAsCustomer } from "./support/customer-login";

/**
 * End-to-end scenario for "Recommended for you" on the home page (Phase 7
 * bonus). It needs the real backend and the IMDb sample database.
 *
 * Known rows (from DB/data-loading.sql): Woody Allen directed four movies,
 * "Match Point" (tt0416320), "Melinda and Melinda" (tt0378947), "Hollywood
 * Ending" (tt0278823) and "Anything Else" (tt0313792).
 */
const BACKEND = environment.backendBaseUrl;

test.beforeEach(({ page }) => loginAsCustomer(page));

test.describe("Recommended for you", () => {
  test("shows movies like the one the customer opened, but not that movie", async ({
    page,
  }) => {
    // opening the movie page saves it in the browsing history
    await Promise.all([
      page.waitForResponse(
        (response) =>
          response.url() === `${BACKEND}/api/v1/movie/movie/tt0416320` &&
          response.status() === 200,
      ),
      page.goto("/movies/tt0416320"),
    ]);

    await page.goto("/home");
    const section = page.locator("section#recommended").filter({
      has: page.getByRole("heading", { name: "Recommended for you" }),
    });
    await expect(section).toBeVisible();

    // the movie that was opened is never recommended again
    await expect(section.locator('a[href="/movies/tt0416320"]')).toHaveCount(0);
    // the other movies of the same director score the most
    await expect(
      section
        .locator(
          'a[href="/movies/tt0378947"], a[href="/movies/tt0278823"], a[href="/movies/tt0313792"]',
        )
        .first(),
    ).toBeVisible();
  });

  test("answers 401 without a login", async ({ request }) => {
    // the request fixture has no cookies, so there is no customer session
    const response = await request.get(`${BACKEND}/api/v1/recommendation`);
    expect(response.status(), "recommendation endpoint status").toBe(401);
    expect(await response.json()).toEqual({ error: "Not authenticated" });
  });
});
