import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { Genre } from '../../models/genre.model';
import { GenreService } from '../../services/genre.service';

@Component({
  imports: [RouterLink],
  selector: 'app-browse',
  templateUrl: './browse.html',
})
export class Browse implements OnInit {
  private readonly genreService = inject(GenreService);

  protected readonly characters = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789*'.split('');

  protected readonly genres = signal<Genre[]>([]);

  protected readonly errorMessage = signal('');

  ngOnInit(): void {
    this.genreService.getAll().subscribe({
      next: (response) => {
        this.genres.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Loading genres failed:', error);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
