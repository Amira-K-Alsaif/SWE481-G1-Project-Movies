import { expect, Page } from "@playwright/test";

/**
 * Shared end-to-end login step (Phase 6): the customer pages need a customer
 * session, so a test that opens them logs in first. Customer 490001
 * jbrown@ics185.edu / keyboard (DB/data-loading.sql).
 */
export async function loginAsCustomer(page: Page): Promise<void> {
  await page.goto("/");
  await page.fill("#email", "jbrown@ics185.edu");
  await page.fill("#password", "keyboard");
  await page.getByRole("button", { name: "Sign In" }).click();
  await expect(page).toHaveURL(/\/home$/);
}
