import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { Cart } from '../../models/cart.model';
import { CheckoutService } from '../../services/checkout.service';

/** Checkout page: payment form, then the purchased items as a confirmation */
@Component({
  imports: [RouterLink],
  selector: 'app-checkout',
  templateUrl: './checkout.html',
})
export class Checkout {
  private readonly checkoutService = inject(CheckoutService);

  protected readonly order = signal<Cart | null>(null);

  protected readonly errorMessage = signal('');

  /** Sends the CheckoutRequest fields; on error, shows the message from the response */
  protected placeOrder(
    event: Event,
    firstName: string,
    lastName: string,
    cardNumber: string,
    expirationDate: string,
  ): void {
    event.preventDefault();
    this.errorMessage.set('');
    this.checkoutService.placeOrder({ firstName, lastName, cardNumber, expirationDate }).subscribe({
      next: (response) => {
        this.order.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Placing order failed:', error);
        this.order.set(null);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
