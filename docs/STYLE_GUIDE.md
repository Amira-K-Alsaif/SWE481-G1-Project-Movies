# Fabflix style guide

The look of Fabflix: black, violet and white, built on Bootstrap 5.3 dark mode.
Every page uses Bootstrap classes only. The theme is Bootstrap itself, customised through its Sass variables and utilities in `frontend/src/styles.scss`. That file holds no CSS rules of its own.
Pages do not add their own colors, fonts or `style=""` attributes, and the component CSS files stay empty.

## Rules for every page

- Do not change texts, ids, placeholders or the order of fields. The unit tests and the Playwright tests read them.
- Do not use `style=""`. Use a Bootstrap class (the theme also adds a few Bootstrap utilities, listed below).
- Do not write colors in a component. Use the Bootstrap classes (`btn-primary`, `text-secondary`, `text-bg-primary`) so the theme controls them.
- Use the shared top bar: `<app-navbar (logout)="onLogout()" />`. Keep `onLogout()` in the page.
- Check the page at 375, 768 and 1280 px wide. Nothing may scroll sideways.
- Before the pull request run `npm run lint`, `npm run format` and `npm test`.

## Colors and fonts

| Name    | Value     | Used for                              |
| ------- | --------- | ------------------------------------- |
| Ink     | `#09060f` | Page background                       |
| Surface | `#120c1f` | Cards, top bar, panels                |
| Line    | `#2b2145` | Borders                               |
| Violet  | `#7c3aed` | Main buttons, links, focus            |
| Lilac   | `#c4b5fd` | Links and the second half of the logo |
| White   | `#f5f2fc` | Text                                  |
| Muted   | `#9a90b5` | Secondary text (`text-secondary`)     |

The text uses the default font of Bootstrap. No font is loaded from outside the project.

## Page layout

```html
<app-navbar (logout)="onLogout()" />
<main class="container pb-5">
  <h1 class="mb-3">Page title</h1>
  ...
</main>
```

The employee dashboard uses `<app-navbar [links]="false" subtitle="Employee Dashboard" (logout)="onLogout()" />`.
Add `NavbarComponent` to the `imports` of each page (`../../shared/navbar/navbar.component`).
The number on the Cart link comes from `CartBadgeService` (`shared/cart-badge.service.ts`). The navbar loads it by itself. After a page changes the cart (add, remove, clear, checkout), call `inject(CartBadgeService).refresh()` so the number stays right.

## Buttons and links

| Use                                                  | Classes                  |
| ---------------------------------------------------- | ------------------------ |
| Main action (Search, Add to Cart, Checkout, Sign In) | `btn btn-primary`        |
| Second action (Clear, Back, Previous, Next)          | `btn btn-outline-light`  |
| Destructive action (Remove, Clear Cart)              | `btn btn-outline-danger` |
| Small button                                         | add `btn-sm`             |
| Full width button                                    | add `w-100`              |

## Forms

```html
<form>
  <div class="row g-3">
    <div class="col-12 col-md-6">
      <label class="form-label" for="title">Title</label>
      <input
        class="form-control"
        id="title"
        type="text"
        placeholder="e.g. The Godfather"
      />
    </div>
  </div>
  <div class="d-flex flex-wrap gap-2 mt-3">
    <button class="btn btn-primary" type="submit">Search</button>
    <button class="btn btn-outline-light" type="button">Clear</button>
  </div>
</form>
```

Selects use `form-select` (add `form-select-sm w-auto` for the sort bar).
Put a form inside `<div class="card"><div class="card-body">...</div></div>` when it needs a panel.

## Tables

```html
<div class="table-responsive border rounded-3">
  <table class="table table-striped align-middle mb-0">
    ...
  </table>
</div>
```

## Messages

- Error: `<div class="alert alert-danger">...</div>`
- Success: `<div class="alert alert-success">...</div>`

## Movie card

Used in the movie list and on the home page. The title is an `h5`, and the `div` that follows it starts with the rating `span`. The rating test depends on that order (`h5 + div > span:first-child`).

```html
<div
  class="row row-cols-1 row-cols-sm-2 row-cols-md-3 row-cols-lg-4 row-cols-xl-5 row-cols-xxl-6 g-3"
>
  <div class="col" *ngFor="let movie of movies">
    <div
      class="d-flex flex-column gap-2 p-card rounded-4 min-h-card text-white bg-poster shadow-inset transition-card lift-3-hover shadow-hover-poster-hover h-100"
      [ngClass]="posterHueClass(movie.title)"
    >
      <h5 class="m-0 fw-bolder fs-card-title lh-title tracking-tight">
        <a
          class="text-reset text-decoration-none text-decoration-underline-hover"
          [routerLink]="['/movies', movie.id]"
          >{{ movie.title }}</a
        >
      </h5>
      <div class="mt-auto d-flex align-items-center gap-3 small">
        <span
          class="badge rounded-pill bg-white text-plum fw-bolder fs-pill d-inline-flex flex-row-reverse gap-1"
          ><span>{{ movie.rating }}</span
          ><span aria-hidden="true">★</span></span
        >
        <span>{{ movie.year }}</span>
      </div>
      <p class="m-0 fs-card-info lh-info">
        <span class="me-1 text-white-50">Director:</span>{{ movie.director }}
      </p>
      <p
        class="m-0 fs-card-info lh-info d-webkit-box box-orient-vertical line-clamp-2 overflow-hidden"
      >
        <span class="me-1 text-white-50">Stars:</span>...
      </p>
      <div class="d-flex flex-wrap gap-1 mt-auto">
        <a
          class="badge rounded-pill bg-white bg-opacity-16 bg-opacity-28-hover border border-white border-opacity-18 text-white fw-medium text-decoration-none text-decoration-underline-hover"
          ...
          >{{ genre.text }}</a
        >
      </div>
    </div>
  </div>
</div>
```

The sizes come from the utilities above (`min-h-card`, `p-card`, `fs-card-title`, `fs-card-info`). The card is tall and slim, the title stays at the top, the rating, year, director and stars sit in the middle (`mt-auto` on the meta row) and the genres sit at the bottom. The grid shows 1, 2, 3, 4, 5 and 6 cards per row from phone to large screen. Links inside a card have no underline until the mouse is over them.

In the component, expose the helper: `posterHueClass = posterHueClass;` (import it from `../../shared/poster-hue`).
The star sits after the number in the HTML and is shown before it with `flex-row-reverse`, so the text of the first span stays the number the test reads. The poster colour comes from `poster-hue-0` to `poster-hue-7`, defined as a Bootstrap utility in `styles.scss`.

## Back and close buttons

A page that is opened from another page (movie, star, checkout) starts with the shared `<app-back-button />`. The main pages (home, movies, cart, login, dashboard) do not have it.

```html
<main class="container pb-5">
  <app-back-button [showClose]="true" />
  ...
</main>
```

Add `BackButtonComponent` to the `imports` (`../../shared/back-button/back-button.component`).

- **Back** goes to the page the user came from. When the page is opened directly it goes to `/movies`, or to the path in `fallback` (for example `<app-back-button fallback="/cart" />`).
- **X** (`[showClose]="true"`) closes all the movie and star pages and returns to the page where the user started, with its search, sorting and page. `PageOriginService` (`shared/page-origin.service.ts`) remembers that page. The movie and star pages use it. Checkout has only Back.

## Link rows

A list of links to other pages (for example the filmography) uses `list-group-item list-group-item-action bg-transparent d-flex justify-content-between align-items-center`. The arrow at the end of the row is `<span aria-hidden="true" class="fs-4 lh-1 text-primary-emphasis">›</span>`.

## Home page hero

```html
<section class="bg-hero-glow pt-hero-top pb-hero-bottom">
  <div class="container">
    <h1 class="fs-hero fw-bolder lh-hero tracking-tighter mw-hero">
      Discover Great Movies
    </h1>
    ...
  </div>
</section>
```

## Pull request checklist

- [ ] Only Bootstrap classes (including the utilities of `styles.scss`). No `style=""`, no colors, component CSS files empty.
- [ ] Texts, ids, placeholders and field order are unchanged.
- [ ] The page looks right at 375, 768 and 1280 px and matches the design preview.
- [ ] `npm run lint`, `npm run format` and `npm test` pass. The Playwright tests that touch the page pass.

## What `styles.scss` adds to Bootstrap

Only Bootstrap's own mechanisms are used: Sass variables (colors, fonts, card, input and table colors) and the `$utilities` map. The extra classes are Bootstrap utilities: `bg-poster`, `bg-hero-glow`, `poster-hue-0` to `poster-hue-7`, `shadow-inset`, `shadow-hover-poster-hover`, `lift-3-hover`, `transition-card`, `min-h-card`, `p-card`, `mw-hero`, `fs-hero`, `fs-brand`, `fs-card-title`, `fs-card-info`, `fs-pill`, `lh-hero`, `lh-title`, `lh-info`, `tracking-tight`, `tracking-tighter`, `d-webkit-box`, `box-orient-vertical`, `line-clamp-2`, `text-decoration-underline-hover`, `underline-thickness-2`, `bg-opacity-16`, `bg-opacity-28`, `bg-opacity-28-hover`, `border-opacity-18`, `text-plum`.
