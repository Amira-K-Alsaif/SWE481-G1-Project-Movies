# Fabflix style guide

The look of Fabflix: black, violet and white, built on Bootstrap 5.3 dark mode.
Every page uses Bootstrap classes plus the few classes in `frontend/src/styles.css`.
Pages do not add their own colors, fonts or `style=""` attributes, and the component CSS files stay empty.

## Rules for every page

- Do not change texts, ids, placeholders or the order of fields. The unit tests and the Playwright tests read them.
- Do not use `style=""`. Use a Bootstrap class, or one of the classes below.
- Do not write colors in a component. Use the Bootstrap classes (`btn-primary`, `text-secondary`, `text-bg-primary`) so the theme controls them.
- Use the shared top bar: `<app-navbar (logout)="onLogout()" />`. Keep `onLogout()` in the page.
- Check the page at 375, 768 and 1280 px wide. Nothing may scroll sideways.
- Before the pull request run `npm run lint`, `npm run format` and `npm test`.

## Colors and fonts

| Name | Value | Used for |
| --- | --- | --- |
| Ink | `#09060f` | Page background |
| Surface | `#120c1f` | Cards, top bar, panels |
| Line | `#2b2145` | Borders |
| Violet | `#7c3aed` | Main buttons, links, focus |
| Lilac | `#c4b5fd` | Links and the second half of the logo |
| White | `#f5f2fc` | Text |
| Muted | `#9a90b5` | Secondary text (`text-secondary`) |

Headings and the logo use Bricolage Grotesque. Everything else uses Figtree. Both load from Google Fonts in `index.html`.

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

## Buttons and links

| Use | Classes |
| --- | --- |
| Main action (Search, Add to Cart, Checkout, Sign In) | `btn btn-primary` |
| Second action (Clear, Back, Previous, Next) | `btn btn-outline-light` |
| Destructive action (Remove, Clear Cart) | `btn btn-outline-danger` |
| Small button | add `btn-sm` |
| Full width button | add `w-100` |

## Forms

```html
<form>
  <div class="row g-3">
    <div class="col-12 col-md-6">
      <label class="form-label" for="title">Title</label>
      <input class="form-control" id="title" type="text" placeholder="e.g. The Godfather" />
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
<div class="table-responsive">
  <table class="table table-striped align-middle">...</table>
</div>
```

## Messages

- Error: `<div class="alert alert-danger">...</div>`
- Success: `<div class="alert alert-success">...</div>`

## Movie card

Used in the movie list and on the home page. The title is an `h5`, and the `div` that follows it starts with the rating `span`. The rating test depends on that order (`h5 + div > span:first-child`).

```html
<div class="row row-cols-1 row-cols-sm-2 row-cols-lg-4 g-3">
  <div class="col" *ngFor="let movie of movies">
    <div class="movie-card h-100" [ngClass]="posterHueClass(movie.title)">
      <h5 class="movie-card-title">
        <a [routerLink]="['/movies', movie.id]">{{ movie.title }}</a>
      </h5>
      <div class="movie-card-meta">
        <span class="rating-pill">{{ movie.rating }}</span>
        <span>{{ movie.year }}</span>
      </div>
      <p class="movie-card-info">
        <span class="movie-card-label">Director:</span>{{ movie.director }}
        <span class="movie-card-label">Stars:</span>...
      </p>
      <div class="d-flex flex-wrap gap-1 mt-auto">
        <a class="genre-pill" ...>{{ genre.text }}</a>
      </div>
    </div>
  </div>
</div>
```

In the component, expose the helper: `posterHueClass = posterHueClass;` (import it from `../../shared/poster-hue`).
`rating-pill` adds the star with CSS, so the text of the span stays the number only.

## Home page hero

```html
<section class="hero">
  <div class="container">
    <h1 class="hero-title">Discover Great Movies</h1>
    ...
  </div>
</section>
```

## Pull request checklist

- [ ] Only Bootstrap classes and the classes of this guide. No `style=""`, no colors, component CSS files empty.
- [ ] Texts, ids, placeholders and field order are unchanged.
- [ ] The page looks right at 375, 768 and 1280 px and matches the design preview.
- [ ] `npm run lint`, `npm run format` and `npm test` pass. The Playwright tests that touch the page pass.
