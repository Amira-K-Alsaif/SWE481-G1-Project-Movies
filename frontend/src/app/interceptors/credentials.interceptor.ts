import { HttpInterceptorFn } from "@angular/common/http";

/**
 * Sends the session cookies with every request to the backend. The backend
 * keeps the session and the browser only holds its id in an HttpOnly cookie,
 * so a request without credentials would look logged out.
 */
export const credentialsInterceptor: HttpInterceptorFn = (request, next) =>
  next(request.clone({ withCredentials: true }));
