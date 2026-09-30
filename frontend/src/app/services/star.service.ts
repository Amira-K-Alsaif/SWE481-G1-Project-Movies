import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Star } from '../models/star.model';

/** Calls the star endpoints of the backend */
@Injectable({ providedIn: 'root' })
export class StarService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/api/v1`;

  /** GET /api/v1/stars/:id: single star page */
  getById(id: string): Observable<Star> {
    return this.http.get<Star>(`${this.baseUrl}/stars/${id}`);
  }
}
