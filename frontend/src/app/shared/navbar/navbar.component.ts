import { Component, OnInit, inject, input, output } from "@angular/core";
import { RouterLink, RouterLinkActive } from "@angular/router";
import { CartBadgeService } from "../cart-badge.service";

/**
 * The top bar shared by the pages of the site.
 * The page keeps its own `onLogout()` and listens to the `logout` output.
 */
@Component({
  selector: "app-navbar",
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  templateUrl: "./navbar.component.html",
})
export class NavbarComponent implements OnInit {
  cartBadge = inject(CartBadgeService);

  /** Shows the Home, Movies and Cart links. The employee dashboard hides them. */
  links = input(true);

  /** A short text shown next to the logo, for example "Employee Dashboard". */
  subtitle = input("");

  /** Emits when the Logout button is pressed. */
  logout = output<void>();

  /** Loads the number of movies in the cart. */
  ngOnInit() {
    if (this.links()) {
      this.cartBadge.refresh();
    }
  }
}
