/** One movie in the shopping cart. */
export interface CartItem {
  movieId: string;
  title: string;
  quantity: number;
}

/** Response of GET /api/v1/cart (also returned after every cart change and after checkout) */
export interface Cart {
  items: CartItem[];
  totalQuantity: number;
}

/** Body of POST /api/v1/checkout */
export interface CheckoutRequest {
  firstName: string;
  lastName: string;
  cardNumber: string;
  /** ISO date, e.g. "2028-10-01" */
  expirationDate: string;
}
