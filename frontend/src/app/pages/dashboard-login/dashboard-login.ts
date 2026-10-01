import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Employee } from '../../models/auth.model';
import { AuthService } from '../../services/auth.service';

/** Employee login page for the dashboard: email and password form, and a Logout button */
@Component({
  selector: 'app-dashboard-login',
  templateUrl: './dashboard-login.html',
})
export class DashboardLogin {
  private readonly authService = inject(AuthService);

  protected readonly employee = signal<Employee | null>(null);

  protected readonly message = signal('');

  protected readonly errorMessage = signal('');

  /** Sends { email, password }; shows the employee on success, the response error on failure */
  protected login(event: Event, email: string, password: string): void {
    event.preventDefault();
    this.message.set('');
    this.errorMessage.set('');
    this.authService.employeeLogin({ email, password }).subscribe({
      next: (response) => {
        this.employee.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Employee login failed:', error);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }

  /** Logs the employee out; always clickable, so it works while login returns 501 */
  protected logout(): void {
    this.message.set('');
    this.errorMessage.set('');
    this.authService.employeeLogout().subscribe({
      next: () => {
        this.employee.set(null);
        this.message.set('Logged out');
      },
      error: (error: HttpErrorResponse) => {
        console.error('Employee logout failed:', error);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
