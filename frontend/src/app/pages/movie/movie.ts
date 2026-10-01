import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Movie } from '../../models/movie.model';
import { MovieService } from '../../services/movie.service';
import { CartService } from '../../services/cart.service';

/** Single movie page: genre links to browsing and star links to the star page */
@Component({
  imports: [RouterLink],
  selector: 'app-single-movie',
  templateUrl: './movie.html',
})
export class SingleMovie implements OnInit {
  private readonly movieService = inject(MovieService);

  private readonly route = inject(ActivatedRoute);

  private readonly cartService = inject(CartService);

  protected readonly movie = signal<Movie | null>(null);

  protected readonly errorMessage = signal('');

  protected readonly movieId = signal('');

  protected readonly cartMessage = signal('');

  protected readonly cartError = signal('');

  /** Loads the movie every time the :id path param changes */
  ngOnInit(): void {
    this.route.paramMap.subscribe((params) => {
      this.movieId.set(params.get('id') ?? '');
      this.loadMovie(params.get('id') ?? '');
    });
  }

  /** Adds one copy of the movie to the cart; on error, shows the message from the response */
  protected addToCart(movieId: string): void {
    this.cartMessage.set('');
    this.cartError.set('');
    this.cartService.addItem(movieId, 1).subscribe({
      next: (response) => {
        this.cartMessage.set(`Added to cart (${response.totalQuantity} in cart)`);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Adding to cart failed:', error);
        this.cartError.set(error.error?.error ?? error.message);
      },
    });
  }

  /** Calls getById; on error, shows the message from the response body */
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
