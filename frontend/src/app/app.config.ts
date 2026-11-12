import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
} from "@angular/core";
import { provideRouter } from "@angular/router";
import { provideHttpClient } from "@angular/common/http";
import { routes } from "./app.routes";
import { PageOriginService } from "./shared/page-origin.service";

export const appConfig: ApplicationConfig = {
  providers: [
    provideRouter(routes),
    provideHttpClient(),
    // Starts to remember the page before the movie and star pages, from the first navigation.
    provideAppInitializer(() => {
      inject(PageOriginService);
    }),
  ],
};
