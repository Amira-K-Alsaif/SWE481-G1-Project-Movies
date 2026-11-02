import { Injectable, inject } from "@angular/core";
import { HttpClient } from "@angular/common/http";
import { Observable, tap } from "rxjs";
import { environment } from "../../environments/environment";
import { AuthUser } from "../models/models";

@Injectable({ providedIn: "root" })
export class AuthService {
  private http = inject(HttpClient);
  private baseUrl = environment.backendBaseUrl;

  /**
   * The customer who logged in, kept in memory only (lost on page refresh
   * until sessions arrive in Phase 6). The checkout page reads its id.
   */
  currentUser?: AuthUser;

  /** Logs a user in with the given email and password, and remembers the user on success. */
  login(email: string, password: string): Observable<AuthUser> {
    return this.http
      .post<AuthUser>(`${this.baseUrl}/api/v1/user/login`, {
        email,
        password,
      })
      .pipe(tap((user) => (this.currentUser = user)));
  }

  /** Logs the current user out and forgets the user. */
  logout(): Observable<{ success: boolean; message: string }> {
    this.currentUser = undefined;
    return this.http.post<{ success: boolean; message: string }>(
      `${this.baseUrl}/api/v1/user/logout`,
      {},
    );
  }

  /** Checks whether the user is authenticated. The backend responds 401 if not. */
  authenticate(): Observable<AuthUser> {
    return this.http.get<AuthUser>(`${this.baseUrl}/api/v1/user/authenticate`);
  }
}
