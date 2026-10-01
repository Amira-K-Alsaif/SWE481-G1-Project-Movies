import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { TableMetadata } from '../../models/dashboard.model';
import { DashboardService } from '../../services/dashboard.service';

/** Employee dashboard page: every database table with its columns and their types */
@Component({
  selector: 'app-dashboard-metadata',
  templateUrl: './dashboard-metadata.html',
})
export class DashboardMetadata implements OnInit {
  private readonly dashboardService = inject(DashboardService);

  protected readonly tables = signal<TableMetadata[]>([]);

  protected readonly errorMessage = signal('');

  /** Loads the metadata; on error, shows the message from the response body */
  ngOnInit(): void {
    this.dashboardService.metadata().subscribe({
      next: (response) => {
        this.tables.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Loading metadata failed:', error);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
