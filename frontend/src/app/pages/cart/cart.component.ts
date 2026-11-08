import { Component, Injectable, OnInit, inject } from "@angular/core";
import { CommonModule } from "@angular/common";
import { RouterModule, Router } from "@angular/router";
import { FormsModule } from "@angular/forms";
import { AuthService } from "../../services/auth.service";
import { CartService } from "../../services/cart.service";
import { CartItem } from "../../models/models";
import { NavbarComponent } from "../../shared/navbar/navbar.component";
import { CartBadgeService } from "../../shared/cart-badge.service";

/**
 * The number on the Cart link for this page. The page loads the cart itself and
 * sets the number from it, so the top bar must not ask the backend for the
 * cart a second time.
 */
@Injectable()
class CartPageBadgeService extends CartBadgeService {
  override refresh(): void {
    /** Nothing to do: `CartComponent.loadCart` sets the number. */
  }
}

@Component({
  selector: "app-cart",
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule, NavbarComponent],
  providers: [{ provide: CartBadgeService, useClass: CartPageBadgeService }],
  templateUrl: "./cart.component.html",
  styleUrl: "./cart.component.css",
})
export class CartComponent implements OnInit {
  cartItems: CartItem[] = [];
  private cartBadge = inject(CartBadgeService);

  constructor(
    private authService: AuthService,
    private cartService: CartService,
    private router: Router,
  ) {}

  /** Logs the user out. */
  onLogout() {
    this.authService.logout().subscribe({
      next: () => this.router.navigate(["/"]),
      error: () => this.router.navigate(["/"]),
    });
  }

  /** Loads the cart when the component is initialized. */
  ngOnInit() {
    this.loadCart();
  }

  /** Fetches the contents of the cart from the backend. */
  loadCart() {
    this.cartService.getCart().subscribe({
      next: (response) => {
        this.cartItems = response.cart;
        this.cartBadge.count.set(response.cart.length);
      },
    });
  }

  /** Removes a movie from the cart. */
  removeItem(movieId: string) {
    this.cartService.removeItem(movieId).subscribe({
      next: () => this.loadCart(),
    });
  }

  /** Removes all items from the cart. */
  clearCart() {
    this.cartService.clearCart().subscribe({
      next: () => this.loadCart(),
    });
  }

  /** Goes to the checkout page. */
  proceedToCheckout() {
    this.router.navigate(["/checkout"]);
  }
}
