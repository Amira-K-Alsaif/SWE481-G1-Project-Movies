import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Customer } from '../../models/auth.model';
import { AuthService } from '../../services/auth.service';

@Component({
  selector: 'app-login',
  templateUrl: './login.html',
})
export class Login {
  private readonly authService = inject(AuthService);

  protected readonly customer = signal<Customer | null>(null);

  protected readonly message = signal('');

  protected readonly errorMessage = signal('');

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
