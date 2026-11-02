import { Component } from "@angular/core";
import { CommonModule } from "@angular/common";
import { HttpErrorResponse } from "@angular/common/http";
import { FormsModule } from "@angular/forms";
import { RouterModule, Router } from "@angular/router";
import { AuthService } from "../../services/auth.service";

@Component({
  selector: "app-login",
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: "./login.component.html",
  styleUrl: "./login.component.css",
})
export class LoginComponent {
  email = "";
  password = "";
  errorMessage = "";

  constructor(
    private authService: AuthService,
    private router: Router,
  ) {}

  /** Sends the form, then goes to /home; shows the backend's error, or a friendly message when the server fails. */
  onLogin() {
    this.errorMessage = "";
    if (!this.email.trim() || !this.password) {
      this.errorMessage = "Please enter your email and password.";
      return;
    }
    this.authService.login(this.email, this.password).subscribe({
      next: () => this.router.navigate(["/home"]),
      error: (error: HttpErrorResponse) =>
        (this.errorMessage =
          typeof error.error?.error === "string"
            ? error.error.error
            : "Something went wrong. Please try again later."),
    });
  }
}
