import { inject } from "@angular/core";
import { CanActivateFn, Router } from "@angular/router";
import { catchError, map, of } from "rxjs";
import { DashboardService } from "../services/dashboard.service";

/**
 * Lets the dashboard page open only with an employee session. It asks the
 * backend (GET /api/v1/dashboard/authenticate). Without a session (401), with
 * only a customer session (403), or when the backend cannot be reached, it
 * goes to the employee login page ("/dashboard/login").
 */
export const employeeGuard: CanActivateFn = () => {
  const dashboard = inject(DashboardService);
  const router = inject(Router);
  return dashboard.authenticate().pipe(
    map(() => true),
    catchError(() => of(router.createUrlTree(["/dashboard/login"]))),
  );
};
