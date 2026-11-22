import { expect, test } from "@playwright/test";
import { loginAsCustomer } from "./support/customer-login";

/**
 * End-to-end checks of the customer access control (Phase 6). The customer
 * pages open only with a customer session; typing their URL without one
 * lands on the login page ("/"). They need the real backend and database.
 */
const PROTECTED_PAGES = [
  "/home",
  "/movies",
  "/movies/tt0416320",
  "/stars/nm0000008",
  "/cart",
  "/checkout",
  "/confirmation",
];

const LOGIN_PAGE = /\/$/;

/** The URL of `path`, with the query string some pages add (e.g. the movie list). */
const urlOf = (path: string) => new RegExp(`${path}(\\?.*)?$`);

for (const path of PROTECTED_PAGES) {
  test(`opening ${path} directly without logging in lands on the login page`, async ({
    page,
  }) => {
    await page.goto(path);
    await expect(page).toHaveURL(LOGIN_PAGE);
    await expect(page.getByRole("button", { name: "Sign In" })).toBeVisible();
  });
}

test("after logging in every protected page opens, also when its URL is typed", async ({
  page,
}) => {
  await loginAsCustomer(page);
  for (const path of PROTECTED_PAGES) {
    await page.goto(path);
    await expect(page).toHaveURL(urlOf(path));
  }
});

test("the session survives a page refresh, and the login page sends a logged-in customer home", async ({
  page,
}) => {
  await loginAsCustomer(page);
  await page.goto("/movies");
  await page.reload();
  await expect(page).toHaveURL(urlOf("/movies"));

  await page.goto("/");
  await expect(page).toHaveURL(/\/home$/);
});

test("after logging out the protected pages are blocked again", async ({
  page,
}) => {
  await loginAsCustomer(page);
  await page.getByRole("button", { name: "Logout" }).click();
  await expect(page).toHaveURL(LOGIN_PAGE);

  for (const path of PROTECTED_PAGES) {
    await page.goto(path);
    await expect(page).toHaveURL(LOGIN_PAGE);
  }
});

test("the session cookie is HttpOnly and holds no customer data", async ({
  page,
  context,
}) => {
  await loginAsCustomer(page);
  const cookie = (await context.cookies()).find(
    (c) => c.name === "fabflix_customer_sid",
  );
  expect(cookie, "the customer session cookie").toBeDefined();
  expect(cookie?.httpOnly).toBe(true);
  expect(cookie?.sameSite).toBe("Lax");
  expect(cookie?.value).toMatch(/^[A-Za-z0-9_-]{43}$/);
  expect(cookie?.value).not.toContain("490001");
  expect(await page.evaluate(() => document.cookie)).not.toContain(
    "fabflix_customer_sid",
  );
});
