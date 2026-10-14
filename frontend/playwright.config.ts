import { defineConfig } from "@playwright/test";

/**
 * End-to-end tests: a real browser drives the Angular app, which talks to the
 * real backend (default http://localhost:9000) and database.
 *
 * Before running them, start the backend (`sbt run` in backend/). The frontend
 * is started automatically (or reused when `npm start` is already running).
 *
 *   npx playwright test
 */
export default defineConfig({
  testDir: "./e2e",
  timeout: 30_000,
  expect: { timeout: 5_000 },
  retries: 0,
  reporter: [["list"], ["html", { open: "never" }]],
  use: {
    baseURL: process.env["FRONTEND_URL"] ?? "http://localhost:4200",
    headless: true,
    actionTimeout: 5_000,
    launchOptions: {
      // Optional: use an already installed Chromium instead of Playwright's.
      executablePath: process.env["PLAYWRIGHT_CHROMIUM_PATH"] || undefined,
    },
  },
  webServer: {
    command: "npm start",
    url: "http://localhost:4200",
    reuseExistingServer: true,
    timeout: 180_000,
  },
});
