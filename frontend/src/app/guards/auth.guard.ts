import { inject } from "@angular/core";
import { CanActivateFn, Router } from "@angular/router";
import { catchError, map, of } from "rxjs";
import { AuthService } from "../services/auth.service";

/**
 * Lets a customer page open only with a customer session. It uses
 * `AuthService.currentUser` when it is set, and otherwise asks the backend
 * (GET /api/v1/user/authenticate). Without a session, or when the backend
 * cannot be reached, it goes to the login page ("/").
 */
export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (auth.currentUser) {
    return true;
  }
  return auth.restoreSession().pipe(
    map(() => true),
    catchError(() => of(router.createUrlTree(["/"]))),
  );
};

/**
 * Keeps a customer who is already logged in away from the login page: it
 * goes to /home instead. Without a session the login page opens.
 */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (auth.currentUser) {
    return router.createUrlTree(["/home"]);
  }
  return auth.restoreSession().pipe(
    map(() => router.createUrlTree(["/home"])),
    catchError(() => of(true)),
  );
};
