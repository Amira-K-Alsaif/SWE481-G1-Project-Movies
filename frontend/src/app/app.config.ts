import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
} from "@angular/core";
import { provideRouter } from "@angular/router";
import { provideHttpClient, withInterceptors } from "@angular/common/http";
import { routes } from "./app.routes";
import { PageOriginService } from "./shared/page-origin.service";
import { credentialsInterceptor } from "./interceptors/credentials.interceptor";
import { sessionExpiredInterceptor } from "./interceptors/session-expired.interceptor";

export const appConfig: ApplicationConfig = {
  providers: [
    provideRouter(routes),
    // Every request sends the session cookies; a 401 on an open page goes back to the login page.
    provideHttpClient(
      withInterceptors([credentialsInterceptor, sessionExpiredInterceptor]),
    ),
    // Starts to remember the page before the movie and star pages, from the first navigation.
    provideAppInitializer(() => {
      inject(PageOriginService);
    }),
  ],
};
