import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { ImportResult, ImportStarted } from '../models/import.model';

@Injectable({ providedIn: 'root' })
export class ImportService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/api/v1`;

  start(mains: File, actors: File, casts: File): Observable<ImportStarted> {
    const body = new FormData();
    body.append('mains', mains);
    body.append('actors', actors);
    body.append('casts', casts);
    return this.http.post<ImportStarted>(`${this.baseUrl}/dashboard/imports`, body);
  }

  getStatus(importId: string): Observable<ImportResult> {
    return this.http.get<ImportResult>(`${this.baseUrl}/dashboard/imports/${importId}`);
  }
}
