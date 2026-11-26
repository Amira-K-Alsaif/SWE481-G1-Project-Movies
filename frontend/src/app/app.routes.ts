import { Routes } from "@angular/router";
import { HomeComponent } from "./pages/home/home.component";
import { LoginComponent } from "./pages/login/login.component";
import { MovieListComponent } from "./pages/movie-list/movie-list.component";
import { MovieDetailComponent } from "./pages/movie-detail/movie-detail.component";
import { StarDetailComponent } from "./pages/star-detail/star-detail.component";
import { CartComponent } from "./pages/cart/cart.component";
import { CheckoutComponent } from "./pages/checkout/checkout.component";
import { ConfirmationComponent } from "./pages/confirmation/confirmation.component";
import { DashboardLoginComponent } from "./pages/dashboard-login/dashboard-login.component";
import { DashboardComponent } from "./pages/dashboard/dashboard.component";
import { authGuard, guestGuard } from "./guards/auth.guard";
import { employeeGuard } from "./guards/employee.guard";

export const routes: Routes = [
  { path: "", component: LoginComponent, canActivate: [guestGuard] },
  { path: "home", component: HomeComponent, canActivate: [authGuard] },
  { path: "movies", component: MovieListComponent, canActivate: [authGuard] },
  {
    path: "movies/:id",
    component: MovieDetailComponent,
    canActivate: [authGuard],
  },
  {
    path: "stars/:id",
    component: StarDetailComponent,
    canActivate: [authGuard],
  },
  { path: "cart", component: CartComponent, canActivate: [authGuard] },
  { path: "checkout", component: CheckoutComponent, canActivate: [authGuard] },
  {
    path: "confirmation",
    component: ConfirmationComponent,
    canActivate: [authGuard],
  },
  { path: "dashboard/login", component: DashboardLoginComponent },
  {
    path: "dashboard",
    component: DashboardComponent,
    canActivate: [employeeGuard],
  },
  { path: "**", redirectTo: "" }, // 404 redirect to home
];
