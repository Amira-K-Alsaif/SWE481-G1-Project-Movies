import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { Cart } from '../../models/cart.model';
import { CartService } from '../../services/cart.service';

/** Shopping cart page: items with quantity controls, a movie id form, and a checkout link */
@Component({
  imports: [RouterLink],
  selector: 'app-cart',
  templateUrl: './cart.html',
})
export class ShoppingCart implements OnInit {
  private readonly cartService = inject(CartService);

  protected readonly cart = signal<Cart | null>(null);

  protected readonly errorMessage = signal('');

  /** Loads the cart; on error, shows the message from the response body */
  ngOnInit(): void {
    this.errorMessage.set('');
    this.cartService.get().subscribe({
      next: (response) => {
        this.cart.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Loading cart failed:', error);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }

  /** Sets the quantity of a movie in the cart (higher = increase, lower = decrease) */
  protected updateItem(movieId: string, quantity: string): void {
    if (!movieId) {
      this.errorMessage.set('Enter a movie id');
      return;
    }
    this.errorMessage.set('');
    this.cartService.updateItem(movieId, Number(quantity)).subscribe({
      next: (response) => {
        this.cart.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Updating cart item failed:', error);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }

  /** Removes a movie from the cart */
  protected removeItem(movieId: string): void {
    if (!movieId) {
      this.errorMessage.set('Enter a movie id');
      return;
    }
    this.errorMessage.set('');
    this.cartService.removeItem(movieId).subscribe({
      next: (response) => {
        this.cart.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Removing cart item failed:', error);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
