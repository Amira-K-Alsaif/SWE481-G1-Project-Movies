import { Component, input, output } from "@angular/core";
import { RouterLink, RouterLinkActive } from "@angular/router";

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
export class NavbarComponent {
  /** Shows the Home, Movies and Cart links. The employee dashboard hides them. */
  links = input(true);

  /** A short text shown next to the logo, for example "Employee Dashboard". */
  subtitle = input("");

  /** Emits when the Logout button is pressed. */
  logout = output<void>();
}
