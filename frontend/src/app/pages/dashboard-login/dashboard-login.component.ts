import { Component } from "@angular/core";
import { CommonModule } from "@angular/common";
import { HttpErrorResponse } from "@angular/common/http";
import { FormsModule } from "@angular/forms";
import { Router, RouterModule } from "@angular/router";
import { DashboardService } from "../../services/dashboard.service";

@Component({
  selector: "app-dashboard-login",
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: "./dashboard-login.component.html",
})
export class DashboardLoginComponent {
  email = "";
  password = "";
  errorMessage = "";

  constructor(
    private dashboardService: DashboardService,
    private router: Router,
  ) {}

  /** Sends the form, then goes to /dashboard; shows the backend's error, or a friendly message when the server fails. */
  onLogin() {
    this.errorMessage = "";
    if (!this.email.trim() || !this.password) {
      this.errorMessage = "Please enter your email and password.";
      return;
    }
    this.dashboardService.login(this.email, this.password).subscribe({
      next: () => this.router.navigate(["/dashboard"]),
      error: (error: HttpErrorResponse) =>
        (this.errorMessage =
          typeof error.error?.error === "string"
            ? error.error.error
            : "Something went wrong. Please try again later."),
    });
  }
}
