import { CanActivateFn } from "@angular/router";

/**
 * Protects the employee dashboard.
 *
 * Expected behavior: asks the backend whether an employee is logged in
 * (DashboardService.authenticate, GET /api/v1/dashboard/authenticate). If the
 * answer is 200 the dashboard opens; otherwise (401 — also for a customer
 * session — or an error) the user is sent to "/dashboard/login".
 */
export const employeeGuard: CanActivateFn = () => {
  // not implemented yet
  return true;
};
