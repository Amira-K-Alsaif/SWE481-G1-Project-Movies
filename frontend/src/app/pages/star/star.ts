import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Star } from '../../models/star.model';
import { StarService } from '../../services/star.service';

@Component({
  imports: [RouterLink],
  selector: 'app-single-star',
  templateUrl: './star.html',
})
export class SingleStar implements OnInit {
  private readonly starService = inject(StarService);

  private readonly route = inject(ActivatedRoute);

  protected readonly star = signal<Star | null>(null);

  protected readonly errorMessage = signal('');

  ngOnInit(): void {
    this.route.paramMap.subscribe((params) => {
      this.loadStar(params.get('id') ?? '');
    });
  }

  private loadStar(id: string): void {
    this.errorMessage.set('');
    this.starService.getById(id).subscribe({
      next: (response) => {
        this.star.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Loading star failed:', error);
        this.star.set(null);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
