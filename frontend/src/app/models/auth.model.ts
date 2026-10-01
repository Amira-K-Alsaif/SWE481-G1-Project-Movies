/** Body of POST /api/v1/auth/login and POST /api/v1/dashboard/auth/login */
export interface LoginRequest {
  email: string;
  password: string;
}

/** Response of POST /api/v1/auth/login (the logged-in customer) */
export interface Customer {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
}

/** Response of POST /api/v1/dashboard/auth/login (the logged-in employee) */
export interface Employee {
  email: string;
  fullname: string;
}
