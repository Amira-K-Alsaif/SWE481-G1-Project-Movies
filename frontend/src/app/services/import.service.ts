import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { ImportResult, ImportStarted } from '../models/import.model';

/** Calls the XML import endpoints of the employee dashboard */
@Injectable({ providedIn: 'root' })
export class ImportService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/api/v1`;

  /** POST /api/v1/dashboard/imports: uploads mains, actors and casts as multipart form data */
  start(mains: File, actors: File, casts: File): Observable<ImportStarted> {
    const body = new FormData();
    body.append('mains', mains);
    body.append('actors', actors);
    body.append('casts', casts);
    return this.http.post<ImportStarted>(`${this.baseUrl}/dashboard/imports`, body);
  }

  /** GET /api/v1/dashboard/imports/:importId: progress or result of an import */
  getStatus(importId: string): Observable<ImportResult> {
    return this.http.get<ImportResult>(`${this.baseUrl}/dashboard/imports/${importId}`);
  }
}
