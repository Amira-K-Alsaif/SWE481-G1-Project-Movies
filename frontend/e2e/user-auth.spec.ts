import { expect, Page, test } from "@playwright/test";
import { environment } from "../src/environments/environment";

/**
 * End-to-end journeys of the customer login (User API, Phase 3). They need the
 * real backend and the IMDb sample database: customer 490001
 * jbrown@ics185.edu / keyboard (DB/data-loading.sql).
 *
 * Until Phase 4 the backend answers 501, so the journeys fail on the first
 * step ("expected /home ...").
 */
const BACKEND = environment.backendBaseUrl;

async function login(page: Page, email: string, password: string) {
  await page.goto("/");
  await page.fill("#email", email);
  await page.fill("#password", password);
  await page.getByRole("button", { name: "Sign In" }).click();
}

/** Asks the backend, with the page's cookies, who is logged in. */
async function authenticateStatus(page: Page): Promise<number> {
  const response = await page.request.get(
    `${BACKEND}/api/v1/user/authenticate`,
  );
  return response.status();
}

test("journey: a customer logs in, reaches the home page and is recognised by the backend", async ({
  page,
}) => {
  await login(page, "jbrown@ics185.edu", "keyboard");
  await expect(page).toHaveURL(/\/home$/);
  expect(await authenticateStatus(page)).toBe(200);
});

test("journey: a customer logs out, goes back to the login page and the session is over", async ({
  page,
}) => {
  await login(page, "jbrown@ics185.edu", "keyboard");
  await expect(page).toHaveURL(/\/home$/);

  await page.getByRole("button", { name: "Logout" }).click();
  await expect(page).toHaveURL(/\/$/);
  expect(await authenticateStatus(page)).toBe(401);
});

test("journey: a wrong password shows the error and keeps the customer on the login page", async ({
  page,
}) => {
  await login(page, "jbrown@ics185.edu", "wrong-password");
  await expect(page.getByText("Invalid email or password")).toBeVisible();
  await expect(page).toHaveURL(/\/$/);
  expect(await authenticateStatus(page)).toBe(401);
});

test("journey: a customer cannot open the employee dashboard", async ({
  page,
}) => {
  await login(page, "jbrown@ics185.edu", "keyboard");
  await expect(page).toHaveURL(/\/home$/);
  await page.goto("/dashboard");
  await expect(page).toHaveURL(/\/dashboard\/login$/);
});
