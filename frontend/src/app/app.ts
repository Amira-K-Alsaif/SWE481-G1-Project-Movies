import { Component, inject, signal } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { HttpClient } from '@angular/common/http';
 import { environment } from '../environments/environment';
interface HealthResponse {
  status: string;
  message: string;
}

@Component({
  imports: [RouterOutlet],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {

  protected readonly title = signal('frontend');

  private readonly http = inject(HttpClient);

  protected readonly backendMessage = signal('Checking backend...');

  constructor() {
    this.http
    .get<HealthResponse>(`${environment.apiUrl}/health`)      .subscribe({
        next: (response) => {
          this.backendMessage.set(response.message);
        },
        error: (error) => {
          console.error('Backend connection failed:', error);
          this.backendMessage.set('Backend connection failed');
        }
      });
  }
}