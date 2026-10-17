import { CanActivateFn } from "@angular/router";

/**
 * Protects the customer pages.
 *
 * Expected behavior: asks the backend whether a customer is logged in
 * (AuthService.authenticate, GET /api/v1/user/authenticate). If the answer is
 * 200 the page opens; otherwise (401, error) the user is sent to the login
 * page ("/").
 *
 * Not wired in app.routes.ts yet: home, movies and cart are other team
 * members' routes.
 */
export const authGuard: CanActivateFn = () => {
  // not implemented yet
  return true;
};
