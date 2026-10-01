import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { AddStarRequest, NewStar, TableMetadata } from '../models/dashboard.model';

/** Calls the employee dashboard endpoints of the backend */
@Injectable({ providedIn: 'root' })
export class DashboardService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/api/v1`;

  /** GET /api/v1/dashboard/metadata: show database metadata */
  metadata(): Observable<TableMetadata[]> {
    return this.http.get<TableMetadata[]>(`${this.baseUrl}/dashboard/metadata`);
  }

  /** POST /api/v1/dashboard/stars: add new star */
  addStar(star: AddStarRequest): Observable<NewStar> {
    return this.http.post<NewStar>(`${this.baseUrl}/dashboard/stars`, star);
  }
}
