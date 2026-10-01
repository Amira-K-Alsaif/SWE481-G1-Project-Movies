import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { AddMovieRequest, NewMovie } from '../../models/dashboard.model';
import { DashboardService } from '../../services/dashboard.service';

/** Employee dashboard page: add a new movie with one star and one genre */
@Component({
  imports: [RouterLink],
  selector: 'app-dashboard-add-movie',
  templateUrl: './dashboard-add-movie.html',
})
export class DashboardAddMovie {
  private readonly dashboardService = inject(DashboardService);

  protected readonly newMovie = signal<NewMovie | null>(null);

  protected readonly errorMessage = signal('');

  /** Sends the movie with its star and genre; shows the new movie and the procedure messages */
  protected addMovie(
    event: Event,
    title: string,
    year: string,
    director: string,
    starName: string,
    genreName: string,
  ): void {
    event.preventDefault();
    this.errorMessage.set('');
    const movie: AddMovieRequest = { title, year: Number(year), director, starName, genreName };
    this.dashboardService.addMovie(movie).subscribe({
      next: (response) => {
        this.newMovie.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Adding movie failed:', error);
        this.newMovie.set(null);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
