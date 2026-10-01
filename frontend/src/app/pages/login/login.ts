import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Customer } from '../../models/auth.model';
import { AuthService } from '../../services/auth.service';

/** Customer login page: email and password form, and a Logout button */
@Component({
  selector: 'app-login',
  templateUrl: './login.html',
})
export class Login {
  private readonly authService = inject(AuthService);

  protected readonly customer = signal<Customer | null>(null);

  protected readonly message = signal('');

  protected readonly errorMessage = signal('');

  /** Sends { email, password }; shows the customer on success, the response error on failure */
  protected login(event: Event, email: string, password: string): void {
    event.preventDefault();
    this.message.set('');
    this.errorMessage.set('');
    this.authService.login({ email, password }).subscribe({
      next: (response) => {
        this.customer.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Login failed:', error);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }

  /** Logs out; always clickable, so it works while login returns 501 */
  protected logout(): void {
    this.message.set('');
    this.errorMessage.set('');
    this.authService.logout().subscribe({
      next: () => {
        this.customer.set(null);
        this.message.set('Logged out');
      },
      error: (error: HttpErrorResponse) => {
        console.error('Logout failed:', error);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
