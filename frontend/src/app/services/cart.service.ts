import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Cart } from '../models/cart.model';

/** Calls the shopping cart endpoints of the backend */
@Injectable({ providedIn: 'root' })
export class CartService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/api/v1`;

  /** GET /api/v1/cart: view shopping cart */
  get(): Observable<Cart> {
    return this.http.get<Cart>(`${this.baseUrl}/cart`);
  }

  /** POST /api/v1/cart/items: add to shopping cart */
  addItem(movieId: string, quantity: number): Observable<Cart> {
    return this.http.post<Cart>(`${this.baseUrl}/cart/items`, { movieId, quantity });
  }

  /** PUT /api/v1/cart/items/:movieId: increase or decrease movie quantity */
  updateItem(movieId: string, quantity: number): Observable<Cart> {
    return this.http.put<Cart>(`${this.baseUrl}/cart/items/${movieId}`, { quantity });
  }

  /** DELETE /api/v1/cart/items/:movieId: remove movie from cart */
  removeItem(movieId: string): Observable<Cart> {
    return this.http.delete<Cart>(`${this.baseUrl}/cart/items/${movieId}`);
  }
}
