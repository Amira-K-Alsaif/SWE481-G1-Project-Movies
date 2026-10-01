import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Genre } from '../models/genre.model';

/** Calls the genre endpoints of the backend */
@Injectable({ providedIn: 'root' })
export class GenreService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/api/v1`;
  /** GET /api/v1/genres: all genres for the browse page */
  getAll(): Observable<Genre[]> {
    return this.http.get<Genre[]>(`${this.baseUrl}/genres`);
  }
}
