import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Customer, Employee, LoginRequest } from '../models/auth.model';

/** Calls the login / logout endpoints of the backend */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/api/v1`;

  /** POST /api/v1/auth/login: customer login */
  login(body: LoginRequest): Observable<Customer> {
    return this.http.post<Customer>(`${this.baseUrl}/auth/login`, body);
  }

  /** POST /api/v1/auth/logout: customer logout (204, no body) */
  logout(): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/auth/logout`, null);
  }

  /** POST /api/v1/dashboard/auth/login: employee login for the dashboard */
  employeeLogin(body: LoginRequest): Observable<Employee> {
    return this.http.post<Employee>(`${this.baseUrl}/dashboard/auth/login`, body);
  }

  /** POST /api/v1/dashboard/auth/logout: employee logout (204, no body) */
  employeeLogout(): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/dashboard/auth/logout`, null);
  }
}
