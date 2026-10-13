/**package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json.Json
import models.{CartModel, CheckoutModel}

@Singleton
class CheckoutController @Inject() (
    cc: ControllerComponents,
    checkoutModel: CheckoutModel,
    cartModel: CartModel
) extends AbstractController(cc) {

  /** Checkout.
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - Validates that all payment fields are present and the cart is not empty
    *   - Checks that the card matches a record in the creditcards table (not customers)
    *   - Records one row in the sales table for each movie
    *   - Clears the cart and returns the purchased items for the confirmation page
    *
    * @request
    *   POST /api/v1/checkout
    * @body
    *   { "firstName": "John", "lastName": "Doe", "cardNumber": "4000123456789010",
    *   "expirationDate": "2028-10-01" }
    *
    * @return
    *   201 Created { "items": [ { "movieId": "tt0111161", "title": "The Shawshank Redemption",
    *   "quantity": 1 } ], "totalQuantity": 1 }
    *
    * @return
    *   400 Bad Request { "success": false, "error": "Missing fields or empty cart" }
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    * @return
    *   422 Unprocessable Entity { "success": false, "error": "Card does not match" }
    */
  def placeOrder = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }
}
**/
