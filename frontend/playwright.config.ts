import { defineConfig } from "@playwright/test";

// Single source for the frontend URL. Override it with the FRONTEND_URL env var.
const FRONTEND_URL = process.env["FRONTEND_URL"] ?? "https://localhost:4200";

/**
 * End-to-end tests: a real browser drives the Angular app, which talks to the
 * real backend (default https://localhost:9443) and database. Both run on
 * HTTPS with the self-signed certificate of scripts/generate-https-cert.sh,
 * so certificate errors are ignored (see README, "Phase 6: HTTPS").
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
    baseURL: FRONTEND_URL,
    headless: true,
    ignoreHTTPSErrors: true,
    actionTimeout: 5_000,
    launchOptions: {
      // Optional: use an already installed Chromium instead of Playwright's.
      executablePath: process.env["PLAYWRIGHT_CHROMIUM_PATH"] || undefined,
    },
  },
  webServer: {
    command: "npm start",
    url: FRONTEND_URL,
    reuseExistingServer: true,
    ignoreHTTPSErrors: true,
    timeout: 180_000,
  },
});
