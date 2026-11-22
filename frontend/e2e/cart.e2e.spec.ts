import { expect, Page, test } from "@playwright/test";
import { loginAsCustomer } from "./support/customer-login";

/**
 * End-to-end user journeys of the Cart (Phase 3). They need the real backend
 * and the IMDb sample database (DB/database-schema.sql + DB/data-loading.sql),
 * like the Movies end-to-end tests.
 *
 * Known rows used below (from DB/data-loading.sql):
 *   - movie tt0416320 "Match Point"
 *   - movie tt0381077 "Casablanca Driver"
 *
 * Each test runs in its own browser context, so each journey starts with an
 * empty cart.
 */
const MATCH_POINT = "/movies/tt0416320";
const CASABLANCA_DRIVER = "/movies/tt0381077";

test.beforeEach(({ page }) => loginAsCustomer(page));

/** Opens the page of a movie and clicks "Add to Cart" once the backend has answered. */
async function addToCart(page: Page, moviePath: string) {
  await page.goto(moviePath);
  await Promise.all([
    page.waitForResponse(
      (response) =>
        response.url().endsWith("/api/v1/cart") &&
        response.request().method() === "POST",
    ),
    page.getByRole("button", { name: "Add to Cart" }).click(),
  ]);
}

test("journey: add two movies, remove one, the other one stays in the cart", async ({
  page,
}) => {
  await addToCart(page, MATCH_POINT);
  await addToCart(page, CASABLANCA_DRIVER);

  await page.goto("/cart");
  await expect(page.getByText("Match Point")).toBeVisible();
  await expect(page.getByText("Casablanca Driver")).toBeVisible();

  await page
    .getByRole("row", { name: /Match Point/ })
    .getByRole("button", { name: "Remove" })
    .click();

  await expect(page.getByText("Match Point")).toHaveCount(0);
  await expect(page.getByText("Casablanca Driver")).toBeVisible();
});

test("journey: add a movie, clear the cart, the page shows that the cart is empty", async ({
  page,
}) => {
  page.on("dialog", (dialog) => dialog.accept());
  await addToCart(page, MATCH_POINT);

  await page.goto("/cart");
  await expect(page.getByText("Match Point")).toBeVisible();

  await page.getByRole("button", { name: "Clear Cart" }).click();

  await expect(page.getByText("Your cart is empty")).toBeVisible();
  await expect(page.getByText("Match Point")).toHaveCount(0);
});

test("journey: pay with a wrong card, the error shows and the customer stays on the payment page", async ({
  page,
}) => {
  await addToCart(page, MATCH_POINT);

  await page.goto("/cart");
  await page.getByRole("button", { name: "Checkout" }).click();
  await expect(page).toHaveURL(/\/checkout/);

  await page.fill("#firstName", "John");
  await page.fill("#lastName", "Doe");
  await page.fill("#cardNumber", "0000000000000000");
  await page.fill("#expiration", "2027-01-01");
  await page.getByRole("button", { name: "Confirm Payment" }).click();

  await expect(page.getByText("Invalid payment information")).toBeVisible();
  await expect(page).toHaveURL(/\/checkout/);
});
