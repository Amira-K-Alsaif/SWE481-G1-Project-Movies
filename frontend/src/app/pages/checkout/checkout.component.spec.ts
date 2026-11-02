import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { provideRouter } from "@angular/router";
import { CheckoutComponent } from "./checkout.component";
import { environment } from "../../../environments/environment";

describe("CheckoutComponent", () => {
  let fixture: ComponentFixture<CheckoutComponent>;
  let component: CheckoutComponent;
  let http: HttpTestingController;
  const checkoutUrl = `${environment.backendBaseUrl}/api/v1/cart/checkout`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [CheckoutComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    fixture = TestBed.createComponent(CheckoutComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
  });

  it("onSubmit sends the payment information to POST /api/v1/cart/checkout", () => {
    component.payment.firstName = "John";
    component.payment.lastName = "Doe";
    component.payment.cardNumber = "4111111111111111";
    component.payment.expiration = "2027-01-01";
    component.onSubmit();
    const calls = http.match((r) => r.url === checkoutUrl);
    expect(calls.length).toBe(1);
    expect(calls[0].request.method).toBe("POST");
    expect(calls[0].request.body.firstName).toBe("John");
    expect(calls[0].request.body.cardNumber).toBe("4111111111111111");
  });
});
