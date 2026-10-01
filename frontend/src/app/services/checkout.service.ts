import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Cart, CheckoutRequest } from '../models/cart.model';

/** Calls the checkout endpoint of the backend */
@Injectable({ providedIn: 'root' })
export class CheckoutService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/api/v1`;

  /** POST /api/v1/checkout: pay and record the sales */
  placeOrder(payment: CheckoutRequest): Observable<Cart> {
    return this.http.post<Cart>(`${this.baseUrl}/checkout`, payment);
  }
}
