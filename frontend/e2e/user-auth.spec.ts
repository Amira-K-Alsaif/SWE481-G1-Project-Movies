import { expect, Page, test } from "@playwright/test";

/**
 * End-to-end journeys of the customer login. They need the real backend and
 * the IMDb sample database: customer 490001 jbrown@ics185.edu / keyboard
 * (DB/data-loading.sql).
 */
async function login(page: Page, email: string, password: string) {
  await page.goto("/");
  await page.fill("#email", email);
  await page.fill("#password", password);
  await page.getByRole("button", { name: "Sign In" }).click();
}

test("journey: a customer logs in and reaches the home page", async ({
  page,
}) => {
  await login(page, "jbrown@ics185.edu", "keyboard");
  await expect(page).toHaveURL(/\/home$/);
});

test("journey: a customer logs out and goes back to the login page", async ({
  page,
}) => {
  await login(page, "jbrown@ics185.edu", "keyboard");
  await expect(page).toHaveURL(/\/home$/);

  await page.getByRole("button", { name: "Logout" }).click();
  await expect(page).toHaveURL(/\/$/);
});

test("journey: a wrong password shows the error and keeps the customer on the login page", async ({
  page,
}) => {
  await login(page, "jbrown@ics185.edu", "wrong-password");
  await expect(page.getByText("Invalid email or password")).toBeVisible();
  await expect(page).toHaveURL(/\/$/);
});
