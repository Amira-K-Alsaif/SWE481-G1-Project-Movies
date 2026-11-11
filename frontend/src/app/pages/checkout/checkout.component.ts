import { Component, OnInit } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { Router, RouterModule } from "@angular/router";
import { CartService } from "../../services/cart.service";
import { AuthService } from "../../services/auth.service";
import { AuthUser } from "../../models/models";
import { NavbarComponent } from "../../shared/navbar/navbar.component";
import { BackButtonComponent } from "../../shared/back-button/back-button.component";

@Component({
  selector: "app-checkout",
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterModule,
    NavbarComponent,
    BackButtonComponent,
  ],
  templateUrl: "./checkout.component.html",
  styleUrl: "./checkout.component.css",
})
export class CheckoutComponent implements OnInit {
  payment = {
    customerId: 0,
    firstName: "",
    lastName: "",
    cardNumber: "",
    expiration: "",
    items: [] as string[],
  };
  errorMessage = "";

  constructor(
    private cartService: CartService,
    private authService: AuthService,
    private router: Router,
  ) {}

  /** Logs the user out. */
  onLogout() {
    this.authService.logout().subscribe({
      next: () => this.router.navigate(["/"]),
      error: () => this.router.navigate(["/"]),
    });
  }

  /** Loads the movies in the cart, which are the items to check out. */
  ngOnInit() {
    this.cartService.getCart().subscribe({
      next: (response) =>
        (this.payment.items = response.cart.map((item) => item.movieId)),
    });
  }

  /** The ID of the logged-in customer, which the login page keeps in `AuthService.currentUser`; 0 when there is none. */
  private get customerId(): number {
    return (
      (this.authService as AuthService & { currentUser?: AuthUser }).currentUser
        ?.id ?? 0
    );
  }

  /** Submits the payment, then goes to the confirmation page; shows the backend's error if the payment is refused. */
  onSubmit() {
    this.errorMessage = "";
    this.payment.customerId = this.customerId;
    this.cartService.checkout(this.payment).subscribe({
      next: () => this.router.navigate(["/confirmation"]),
      error: (error) =>
        (this.errorMessage =
          typeof error.error?.error === "string"
            ? error.error.error
            : "Something went wrong. Please try again later."),
    });
  }
}
