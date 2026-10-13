package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json._
import models.CartModel

/** Controller for cart actions: view, add, remove, clear, and checkout. */
@Singleton
class CartController @Inject() (
  val controllerComponents: ControllerComponents,
  cartModel: CartModel
) extends BaseController {

  /** View cart contents
    *
    * Logic:
    *   - Returns the current cart's contents
    *
    * @request
    *   GET /api/v1/cart
    * @return
    *   200 { "cart": [ { "movieId": "tt1375666", "title": "Inception" }, ... ] }
    */
  def view() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  /** Add item to cart
    *
    * Logic:
    *   - Adds a movie to the cart
    *
    * @request
    *   POST /api/v1/cart
    * @body
    *   { "movieId": "tt1375666"}
    * @return
    *   200 { "message": "Movie added to cart" }
    */
  def add() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  /** Delete movie from cart
    *
    * Logic:
    *   - Removes the movie from the cart
    *
    * @param movieID
    *   Movie to remove
    * @request
    *   DELETE /api/v1/cart/:movieID
    * @return
    *   200 { "message": "Movie removed from cart" }
    */
  def delete(movieID: String) = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  /** Clear cart
    *
    * Logic:
    *   - Removes all items from the cart
    *
    * @request
    *   DELETE /api/v1/cart
    * @return
    *   200 { "message": "Cart cleared successfully" }
    */
  def clear() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  /** Checkout
    *
    * Logic:
    *   - Validates the given payment information
    *   - Records a sale for each cart item and clears the cart on success
    *
    * @request
    *   POST /api/v1/cart/checkout
    * @body
    *   { "customerId": 1, "firstName": "John", "lastName": "Doe", "cardNumber": "4111111111111111", "expiration":
    *   "2027-01-01", "items": [ "tt1375666", "tt0468569" ] }
    * @return
    *   200 { "message": "Checkout successful" } 400 { "success": false, "error": "Invalid payment information" }
    */
  def checkout() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  // --------------------------------------HELPER FUNCTIONS-------------------------------------------------------

  /** Reads the cart's current contents. */
  private def readCart(request: RequestHeader): List[String] =
    throw new NotImplementedError("not implemented yet")

  /** Serializes the cart's contents for storage. */
  private def writeCart(items: List[String]): String =
    throw new NotImplementedError("not implemented yet")
}







/** package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json.Json
import models.{CartModel, MovieModel}

@Singleton
class CartController @Inject() (
    cc: ControllerComponents,
    cartModel: CartModel,
    movieModel: MovieModel
) extends AbstractController(cc) {

  /** View shopping cart.
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - Reads the cart of the current session
    *   - Returns every movie in the cart with its quantity, and the total quantity
    *
    * @request
    *   GET /api/v1/cart
    *
    * @return
    *   200 OK { "items": [ { "movieId": "tt0111161", "title": "The Shawshank Redemption",
    *   "quantity": 1 } ], "totalQuantity": 1 }
    *
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    */
  def get = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Add to shopping cart.
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - Validates that quantity is at least 1
    *   - Returns 404 if no movie has this movieId
    *   - If the movie is already in the cart, adds to its quantity
    *   - Returns the updated cart
    *
    * @request
    *   POST /api/v1/cart/items
    * @body
    *   { "movieId": "tt0111161", "quantity": 1 }
    *
    * @return
    *   201 Created { "items": [ { "movieId": "tt0111161", "title": "The Shawshank Redemption",
    *   "quantity": 1 } ], "totalQuantity": 1 }
    *
    * @return
    *   400 Bad Request { "success": false, "error": "Quantity must be at least 1" }
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    * @return
    *   404 Not Found { "success": false, "error": "Movie not found" }
    */
  def addItem = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Increase or decrease movie quantity.
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - Sets the quantity of the movie to the new value (higher = increase, lower = decrease)
    *   - Validates that quantity is not negative
    *   - Returns 404 if the movie is not in the cart
    *   - Returns the updated cart
    *
    * @request
    *   PUT /api/v1/cart/items/:movieId
    * @param movieId
    *   movie id (path)
    * @body
    *   { "quantity": 3 } (increase) { "quantity": 1 } (decrease)
    *
    * @return
    *   200 OK { "items": [ { "movieId": "tt0111161", "title": "The Shawshank Redemption",
    *   "quantity": 3 } ], "totalQuantity": 3 }
    *
    * @return
    *   400 Bad Request { "success": false, "error": "Quantity cannot be negative" }
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    * @return
    *   404 Not Found { "success": false, "error": "Movie is not in the cart" }
    */
  def updateItem(movieId: String) = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Remove movie from cart.
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - Removes the movie from the cart of the current session
    *   - Returns 404 if the movie is not in the cart
    *   - Returns the updated cart
    *
    * @request
    *   DELETE /api/v1/cart/items/:movieId
    * @param movieId
    *   movie id (path)
    *
    * @return
    *   200 OK { "items": [ { "movieId": "tt0111161", "title": "The Shawshank Redemption",
    *   "quantity": 1 } ], "totalQuantity": 1 }
    *
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    * @return
    *   404 Not Found { "success": false, "error": "Movie is not in the cart" }
    */
  def removeItem(movieId: String) = Action { implicit request =>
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
