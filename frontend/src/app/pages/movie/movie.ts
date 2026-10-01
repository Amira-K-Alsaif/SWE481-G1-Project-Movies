import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Movie } from '../../models/movie.model';
import { MovieService } from '../../services/movie.service';

@Component({
  imports: [RouterLink],
  selector: 'app-single-movie',
  templateUrl: './movie.html',
})
export class SingleMovie implements OnInit {
  private readonly movieService = inject(MovieService);

  private readonly route = inject(ActivatedRoute);

  protected readonly movie = signal<Movie | null>(null);

  protected readonly errorMessage = signal('');

  ngOnInit(): void {
    this.route.paramMap.subscribe((params) => {
      this.loadMovie(params.get('id') ?? '');
    });
  }

  private loadMovie(id: string): void {
    this.errorMessage.set('');
    this.movieService.getById(id).subscribe({
      next: (response) => {
        this.movie.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Loading movie failed:', error);
        this.movie.set(null);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
