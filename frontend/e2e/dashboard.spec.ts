import { expect, Page, test } from "@playwright/test";

/**
 * End-to-end journeys of the employee dashboard (Dashboard API, Phase 3). They
 * need the real backend and database: employee classta@email.edu / classta
 * (DB/database-schema.sql).
 *
 * Every row written here has a name or id starting with "P3E" plus a run
 * number, so runs never collide. In CI the database is thrown away after the
 * job; locally the rows can be removed with the SQL in the README.
 *
 * Until Phase 4 the backend answers 501, so the journeys fail on the first
 * step ("expected /dashboard ...").
 */
const run = String(Date.now() % 10_000_000).padStart(7, "0");

async function loginAsEmployee(page: Page) {
  await page.goto("/dashboard/login");
  await page.fill("#email", "classta@email.edu");
  await page.fill("#password", "classta");
  await page.getByRole("button", { name: "Sign In" }).click();
  await expect(page).toHaveURL(/\/dashboard$/);
}

test("journey: opening /dashboard without logging in leads to the employee login", async ({
  page,
}) => {
  await page.goto("/dashboard");
  await expect(page).toHaveURL(/\/dashboard\/login$/);
});

test("journey: an employee logs in and sees the database metadata", async ({
  page,
}) => {
  await loginAsEmployee(page);
  await page.getByRole("button", { name: "Database Metadata" }).click();
  await expect(page.getByText("Loading metadata...")).toHaveCount(0);
  for (const table of ["movies", "stars", "genres", "employees"]) {
    await expect(page.getByText(table, { exact: true }).first()).toBeVisible();
  }
});

test("journey: an employee adds a star and sees the success message", async ({
  page,
}) => {
  const name = `P3E Star ${run}`;
  await loginAsEmployee(page);
  await page.fill("#starName", name);
  await page.fill("#birthYear", "1985");
  await page.getByRole("button", { name: "Insert Star" }).last().click();
  await expect(
    page.getByText(`Star '${name}' added successfully`),
  ).toBeVisible();
});

test("journey: an employee adds a movie, which can then be opened like any movie", async ({
  page,
}) => {
  const title = `P3E Movie ${run}`;
  await loginAsEmployee(page);
  await page.getByRole("button", { name: "Add Movie" }).first().click();
  await page.fill("#movieTitle", title);
  await page.fill("#movieYear", "2020");
  await page.fill("#movieDirector", "P3E Director");
  await page.fill("#movieStar", `P3E Actor ${run}`);
  await page.fill("#movieGenre", "Drama");

  const [response] = await Promise.all([
    page.waitForResponse(
      (r) =>
        r.url().endsWith("/api/v1/dashboard/movie") &&
        r.request().method() === "POST",
    ),
    page.getByRole("button", { name: "Add Movie" }).last().click(),
  ]);
  await expect(
    page.getByText(`Movie '${title}' added successfully`),
  ).toBeVisible();

  const { id } = (await response.json()) as { id: string };
  await page.goto(`/movies/${id}`);
  await expect(page.getByText(title)).toBeVisible();
});

test("journey: an employee imports XML files and sees the summary", async ({
  page,
}) => {
  const fid = (n: number) => `P3E${run.slice(1)}${n}`; // 10 characters (movies.id)
  const mains = `<?xml version="1.0"?><movies><directorfilms><director><dirname>P3E Director</dirname></director><films>
    <film><fid>${fid(1)}</fid><t>P3E Import One ${run}</t><year>2001</year><cats><cat>Drama</cat></cats></film>
    <film><fid>${fid(2)}</fid><t>P3E Import Two ${run}</t><year>2002</year><cats><cat>Drama</cat></cats></film>
    </films></directorfilms></movies>`;
  const actors = `<?xml version="1.0"?><actors><actor><stagename>P3E Import Actor ${run}</stagename><dob>1970</dob></actor></actors>`;
  const casts = `<?xml version="1.0"?><casts><dirfilms><filmc><m><f>${fid(1)}</f><t>P3E Import One ${run}</t><a>P3E Import Actor ${run}</a></m></filmc></dirfilms></casts>`;

  await loginAsEmployee(page);
  await page.getByRole("button", { name: "Import Movies Data" }).click();
  const file = (name: string, content: string) => ({
    name,
    mimeType: "text/xml",
    buffer: Buffer.from(content),
  });
  await page.setInputFiles("#mainsFile", file("mains243.xml", mains));
  await page.setInputFiles("#actorsFile", file("actors63.xml", actors));
  await page.setInputFiles("#castsFile", file("casts124.xml", casts));
  await page.getByRole("button", { name: "Run Import" }).click();

  await expect(page.getByText("Import complete!")).toBeVisible({
    timeout: 30_000,
  });
  await expect(
    page.getByRole("row", { name: /Movies inserted\s*2/ }),
  ).toBeVisible();
  await expect(
    page.getByRole("row", { name: /Stars inserted\s*1/ }),
  ).toBeVisible();
});

test("journey: an employee logs out and can no longer open the dashboard", async ({
  page,
}) => {
  await loginAsEmployee(page);
  await page.getByRole("button", { name: "Logout" }).click();
  await expect(page).toHaveURL(/\/dashboard\/login$/);
  await page.goto("/dashboard");
  await expect(page).toHaveURL(/\/dashboard\/login$/);
});
