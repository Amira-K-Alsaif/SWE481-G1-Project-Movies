import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { AddStarRequest, NewStar } from '../../models/dashboard.model';
import { DashboardService } from '../../services/dashboard.service';

/** Employee dashboard page: add a new star (name required, birth year optional) */
@Component({
  imports: [RouterLink],
  selector: 'app-dashboard-add-star',
  templateUrl: './dashboard-add-star.html',
})
export class DashboardAddStar {
  private readonly dashboardService = inject(DashboardService);

  protected readonly newStar = signal<NewStar | null>(null);

  protected readonly errorMessage = signal('');

  /** Sends the name, and birthYear only when it is filled in; shows the new star on success */
  protected addStar(event: Event, name: string, birthYear: string): void {
    event.preventDefault();
    this.errorMessage.set('');
    const star: AddStarRequest = birthYear ? { name, birthYear: Number(birthYear) } : { name };
    this.dashboardService.addStar(star).subscribe({
      next: (response) => {
        this.newStar.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Adding star failed:', error);
        this.newStar.set(null);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
