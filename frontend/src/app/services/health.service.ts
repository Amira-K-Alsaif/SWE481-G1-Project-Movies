import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

/** Calls the health endpoint of the backend */
@Injectable({ providedIn: 'root' })
export class HealthService {
  private http = inject(HttpClient);
  private baseUrl = environment.apiUrl;
  /** GET /health: checks that the backend is reachable */
  check(): Observable<{ status: string; message: string }> {
    return this.http.get<{ status: string; message: string }>(`${this.baseUrl}/health`);
  }
}
