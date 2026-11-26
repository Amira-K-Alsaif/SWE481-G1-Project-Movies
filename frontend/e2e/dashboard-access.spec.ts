import { expect, Page, test } from "@playwright/test";
import { environment } from "../src/environments/environment";
import { loginAsCustomer } from "./support/customer-login";

/**
 * End-to-end checks of the employee access control (Phase 6). The dashboard
 * page opens only with an employee session; typing its URL without one lands
 * on the employee login page, and so does a customer session. The dashboard
 * endpoints answer 401 / 403 on their own. They need the real backend and
 * database: employee classta@email.edu / classta (DB/database-schema.sql).
 */
const BACKEND = environment.backendBaseUrl;
const EMPLOYEE_LOGIN = /\/dashboard\/login$/;

async function loginAsEmployee(page: Page) {
  await page.goto("/dashboard/login");
  await page.fill("#email", "classta@email.edu");
  await page.fill("#password", "classta");
  await page.getByRole("button", { name: "Sign In" }).click();
  await expect(page).toHaveURL(/\/dashboard$/);
}

test("opening /dashboard directly without logging in lands on the employee login", async ({
  page,
}) => {
  await page.goto("/dashboard");
  await expect(page).toHaveURL(EMPLOYEE_LOGIN);
  await expect(page.getByRole("button", { name: "Sign In" })).toBeVisible();
});

test("opening /dashboard with only a customer session lands on the employee login", async ({
  page,
}) => {
  await loginAsCustomer(page);
  await page.goto("/dashboard");
  await expect(page).toHaveURL(EMPLOYEE_LOGIN);
});

test("after the employee login /dashboard opens, also when typed and after a refresh", async ({
  page,
}) => {
  await loginAsEmployee(page);
  await page.goto("/dashboard");
  await expect(page).toHaveURL(/\/dashboard$/);
  await page.reload();
  await expect(page).toHaveURL(/\/dashboard$/);
});

test("after the employee logs out /dashboard is blocked again", async ({
  page,
}) => {
  await loginAsEmployee(page);
  await page.getByRole("button", { name: "Logout" }).click();
  await expect(page).toHaveURL(EMPLOYEE_LOGIN);
  await page.goto("/dashboard");
  await expect(page).toHaveURL(EMPLOYEE_LOGIN);
});

test("the employee session cookie is HttpOnly and holds no employee data", async ({
  page,
  context,
}) => {
  await loginAsEmployee(page);
  const cookie = (await context.cookies()).find(
    (c) => c.name === "fabflix_employee_sid",
  );
  expect(cookie, "the employee session cookie").toBeDefined();
  expect(cookie?.httpOnly).toBe(true);
  expect(cookie?.value).toMatch(/^[A-Za-z0-9_-]{43}$/);
});

test("the dashboard API answers 401 without a session and 403 with a customer session", async ({
  page,
}) => {
  const metadata = `${BACKEND}/api/v1/dashboard/metadata`;
  const withoutSession = await page.request.get(metadata);
  expect(withoutSession.status()).toBe(401);

  await loginAsCustomer(page);
  const asCustomer = await page.request.get(metadata);
  expect(asCustomer.status()).toBe(403);
});
