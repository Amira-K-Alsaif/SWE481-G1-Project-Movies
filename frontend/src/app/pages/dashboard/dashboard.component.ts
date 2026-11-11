import { Component, OnInit } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { HttpErrorResponse } from "@angular/common/http";
import { Router, RouterModule } from "@angular/router";
import { DashboardService } from "../../services/dashboard.service";
import { ImportResult, TableMetadata } from "../../models/models";
import { NavbarComponent } from "../../shared/navbar/navbar.component";

@Component({
  selector: "app-dashboard",
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, NavbarComponent],
  templateUrl: "./dashboard.component.html",
})
export class DashboardComponent implements OnInit {
  activeTab: "star" | "metadata" | "movie" | "import" = "star";

  // Insert star form
  starName = "";
  starBirthYear: number | null = null;
  starSuccessMessage = "";
  starErrorMessage = "";

  // Metadata
  metadata: TableMetadata[] = [];
  metadataLoaded = false;
  metadataError = "";

  // Add movie form
  movie = {
    title: "",
    year: null as number | null,
    director: "",
    starName: "",
    genreName: "",
  };
  movieSuccessMessage = "";
  movieErrorMessage = "";

  // Import XML form
  mainsFile: File | null = null;
  actorsFile: File | null = null;
  castsFile: File | null = null;
  importing = false;
  importResult: ImportResult | null = null;
  importError = "";

  /** The message shown when the backend fails or cannot be reached. */
  private readonly friendlyError =
    "Something went wrong. Please try again later.";

  constructor(
    public dashboardService: DashboardService,
    private router: Router,
  ) {}

  /** Preloads the metadata when the component is initialized. */
  ngOnInit() {
    this.loadMetadata();
  }

  /** Logs the employee out, then goes back to the employee login page. */
  onLogout() {
    this.dashboardService.logout().subscribe({
      next: () => this.router.navigate(["/dashboard/login"]),
      error: () => this.router.navigate(["/dashboard/login"]),
    });
  }

  /** Inserts a new star from the star form. */
  insertStar() {
    this.starSuccessMessage = "";
    this.starErrorMessage = "";

    const name = this.starName.trim();
    if (!name) {
      this.starErrorMessage = "Star name is required";
      return;
    }
    if (this.starBirthYear !== null && !this.isValidYear(this.starBirthYear)) {
      this.starErrorMessage = "Invalid birth year";
      return;
    }

    this.dashboardService
      .insertStar(name, this.starBirthYear ?? undefined)
      .subscribe({
        next: (response) => (this.starSuccessMessage = response.message),
        error: (error: HttpErrorResponse) =>
          (this.starErrorMessage = this.errorText(error)),
      });
  }

  /** Loads the database metadata (tables and columns). */
  loadMetadata() {
    this.metadataError = "";
    this.dashboardService.getMetadata().subscribe({
      next: (metadata) => {
        this.metadata = metadata;
        this.metadataLoaded = true;
      },
      error: (error: HttpErrorResponse) =>
        (this.metadataError = this.errorText(error)),
    });
  }

  /** Adds a new movie from the movie form. */
  addMovie() {
    this.movieSuccessMessage = "";
    this.movieErrorMessage = "";

    const title = this.movie.title.trim();
    const director = this.movie.director.trim();
    const starName = this.movie.starName.trim();
    const genreName = this.movie.genreName.trim();
    const year = this.movie.year;
    if (!title || !director || !starName || !genreName || year === null) {
      this.movieErrorMessage = "All fields are required";
      return;
    }
    if (!this.isValidYear(year)) {
      this.movieErrorMessage = "Invalid year";
      return;
    }

    this.dashboardService
      .addMovie({ title, year, director, starName, genreName })
      .subscribe({
        next: (response) => (this.movieSuccessMessage = response.message),
        error: (error: HttpErrorResponse) =>
          (this.movieErrorMessage = this.errorText(error)),
      });
  }

  /** Stores the file chosen in a file input as the mains, actors or casts file. */
  onFileSelected(event: Event, type: "mains" | "actors" | "casts") {
    const file = (event.target as HTMLInputElement).files?.[0] ?? null;
    if (type === "mains") {
      this.mainsFile = file;
    } else if (type === "actors") {
      this.actorsFile = file;
    } else {
      this.castsFile = file;
    }
  }

  /** Uploads the three selected XML files to be imported. */
  triggerImport() {
    this.importResult = null;
    this.importError = "";

    if (!this.mainsFile || !this.actorsFile || !this.castsFile) {
      this.importError = "Please upload all three files: mains, actors, casts";
      return;
    }

    this.importing = true;
    this.dashboardService
      .importXml(this.mainsFile, this.actorsFile, this.castsFile)
      .subscribe({
        next: (result) => {
          this.importResult = result;
          this.importing = false;
        },
        error: (error: HttpErrorResponse) => {
          this.importError = this.errorText(error);
          this.importing = false;
        },
      });
  }

  /** Whether a year typed in a form is a positive whole number. */
  private isValidYear(year: number): boolean {
    return Number.isInteger(year) && year > 0;
  }

  /** The error text sent by the backend, or the friendly message if there is none. */
  private errorText(error: HttpErrorResponse): string {
    const message = error.error?.error;
    return typeof message === "string" ? message : this.friendlyError;
  }
}
