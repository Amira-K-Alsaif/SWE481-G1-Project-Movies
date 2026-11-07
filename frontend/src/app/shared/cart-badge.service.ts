import { Injectable, inject, signal } from "@angular/core";
import { HttpClient } from "@angular/common/http";
import { environment } from "../../environments/environment";
import { CartItem } from "../models/models";

/**
 * Keeps the number shown on the Cart link of the top bar.
 * Call `refresh()` after the cart changes. It does nothing when no HttpClient is provided (unit tests).
 */
@Injectable({ providedIn: "root" })
export class CartBadgeService {
  private http = inject(HttpClient, { optional: true });

  /** The number of movies in the cart. */
  readonly count = signal(0);

  /** Reads the cart from the backend and updates the count. Errors keep the old count. */
  refresh(): void {
    this.http
      ?.get<{ cart: CartItem[] }>(`${environment.backendBaseUrl}/api/v1/cart`)
      .subscribe({
        next: (response) => this.count.set(response.cart.length),
        error: () => undefined,
      });
  }
}
