import { HttpErrorResponse, HttpInterceptorFn } from "@angular/common/http";
import { inject } from "@angular/core";
import { Router } from "@angular/router";
import { catchError, throwError } from "rxjs";
import { AuthService } from "../services/auth.service";

/** Requests whose 401 is an answer, not an ended session: the logins and the session checks of the guards. */
const ANSWERS_401 = [
  "/api/v1/user/login",
  "/api/v1/user/authenticate",
  "/api/v1/dashboard/login",
  "/api/v1/dashboard/authenticate",
];

/**
 * Sends the user back to the login page when the backend answers `401` while
 * a page is open: the session ended on the server (idle timeout, logout in
 * another tab, backend restart). A customer goes to `/` and `currentUser` is
 * cleared, so the next page asks the backend again; an employee goes to
 * `/dashboard/login`. The error still reaches the caller.
 */
export const sessionExpiredInterceptor: HttpInterceptorFn = (request, next) => {
  const router = inject(Router);
  const auth = inject(AuthService);
  return next(request).pipe(
    catchError((error: unknown) => {
      const path = new URL(request.url, "http://localhost").pathname;
      if (
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        !ANSWERS_401.includes(path)
      ) {
        if (path.startsWith("/api/v1/dashboard/")) {
          router.navigate(["/dashboard/login"]);
        } else {
          auth.currentUser = undefined;
          router.navigate(["/"]);
        }
      }
      return throwError(() => error);
    }),
  );
};
