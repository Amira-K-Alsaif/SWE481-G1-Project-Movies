package controllers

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
