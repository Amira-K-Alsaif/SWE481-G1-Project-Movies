import { expect, test } from "@playwright/test";

// End-to-end tests of the Cart in the real Angular app. The backend is replaced
// by page.route(), so no database is needed. The mocked answers follow the
// instructor's API: GET/POST/DELETE /api/v1/cart and POST /api/v1/cart/checkout.

const cart = [
  { movieId: "tt1375666", title: "Inception" },
  { movieId: "tt0468569", title: "The Dark Knight" },
];

test("the cart page lists the movies of the cart", async ({ page }) => {
  await page.route("**/api/v1/cart", (route) =>
    route.fulfill({ status: 200, json: { cart } }),
  );
  await page.goto("/cart");
  await expect(page.getByText("Inception")).toBeVisible();
  await expect(page.getByText("The Dark Knight")).toBeVisible();
});

test("Remove sends DELETE /api/v1/cart/:movieID", async ({ page }) => {
  await page.route("**/api/v1/cart", (route) =>
    route.fulfill({ status: 200, json: { cart } }),
  );
  const removed = page.waitForRequest(
    (r) =>
      r.url().endsWith("/api/v1/cart/tt1375666") && r.method() === "DELETE",
    { timeout: 5000 },
  );
  await page.route("**/api/v1/cart/tt1375666", (route) =>
    route.fulfill({
      status: 200,
      json: { message: "Movie removed from cart" },
    }),
  );
  await page.goto("/cart");
  await page.getByRole("button", { name: "Remove" }).first().click();
  await removed;
});

test("Clear Cart sends DELETE /api/v1/cart", async ({ page }) => {
  await page.route("**/api/v1/cart", (route) =>
    route.request().method() === "DELETE"
      ? route.fulfill({
          status: 200,
          json: { message: "Cart cleared successfully" },
        })
      : route.fulfill({ status: 200, json: { cart } }),
  );
  const cleared = page.waitForRequest(
    (r) => r.url().endsWith("/api/v1/cart") && r.method() === "DELETE",
    { timeout: 5000 },
  );
  await page.goto("/cart");
  await page.getByRole("button", { name: "Clear Cart" }).click();
  await cleared;
});

test("Checkout opens the payment page and a wrong card shows the error", async ({
  page,
}) => {
  await page.route("**/api/v1/cart", (route) =>
    route.fulfill({ status: 200, json: { cart } }),
  );
  await page.route("**/api/v1/cart/checkout", (route) =>
    route.fulfill({
      status: 400,
      json: { success: false, error: "Invalid payment information" },
    }),
  );
  await page.goto("/cart");
  await page.getByRole("button", { name: "Checkout" }).click();
  await expect(page).toHaveURL(/\/checkout/);
  await page.fill("#firstName", "John");
  await page.fill("#lastName", "Doe");
  await page.fill("#cardNumber", "0000000000000000");
  await page.fill("#expiration", "2027-01-01");
  await page.getByRole("button", { name: "Confirm Payment" }).click();
  await expect(page.getByText("Invalid payment information")).toBeVisible();
});
