import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ImportResult } from '../../models/import.model';
import { ImportService } from '../../services/import.service';

/** Employee dashboard page: upload the three XML files and check the import status */
@Component({
  selector: 'app-dashboard-import',
  templateUrl: './dashboard-import.html',
})
export class DashboardImport {
  private readonly importService = inject(ImportService);

  protected readonly importId = signal('');

  protected readonly result = signal<ImportResult | null>(null);

  protected readonly errorMessage = signal('');

  /** Requires all three files, starts the import and keeps the returned importId */
  protected upload(mains: FileList | null, actors: FileList | null, casts: FileList | null): void {
    const mainsFile = mains?.item(0);
    const actorsFile = actors?.item(0);
    const castsFile = casts?.item(0);
    if (!mainsFile || !actorsFile || !castsFile) {
      this.errorMessage.set('Choose the mains, actors and casts files');
      return;
    }
    this.errorMessage.set('');
    this.result.set(null);
    this.importService.start(mainsFile, actorsFile, castsFile).subscribe({
      next: (response) => {
        this.importId.set(response.importId);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Starting import failed:', error);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }

  /** Gets the import status; the id can be typed, so it works while start returns 501 */
  protected checkStatus(importId: string): void {
    if (!importId) {
      this.errorMessage.set('Enter an import id');
      return;
    }
    this.errorMessage.set('');
    this.importService.getStatus(importId).subscribe({
      next: (response) => {
        this.result.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Checking import status failed:', error);
        this.result.set(null);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
