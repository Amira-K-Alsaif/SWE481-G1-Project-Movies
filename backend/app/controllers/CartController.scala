package controllers

import java.util.concurrent.atomic.AtomicReference
import javax.inject._
import play.api.Logger
import play.api.mvc._
import play.api.libs.json._
import models.CartModel
import scala.util.control.NonFatal

/** Controller for cart actions: view, add, remove, clear, and checkout. */
@Singleton
class CartController @Inject() (
  val controllerComponents: ControllerComponents,
  cartModel: CartModel
) extends BaseController {

  /** The movie IDs in the cart, in the order they were added. The cart is kept in the server's memory and is shared by
    * all visitors, because there are no sessions or cookies yet (they belong to Phase 6). The atomic reference keeps
    * concurrent requests from losing each other's changes.
    */
  private val cart = new AtomicReference[List[String]](Nil)

  private val logger = Logger(getClass)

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
    val movieIds = cart.get()
    val titles   = cartModel.findTitles(movieIds)
    val items    = movieIds.flatMap(id => titles.get(id).map(title => Json.obj("movieId" -> id, "title" -> title)))
    Ok(Json.obj("cart" -> items))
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
    request.body.asJson.flatMap(json => (json \ "movieId").asOpt[String]).filter(_.trim.nonEmpty) match {
      case Some(movieId) =>
        cart.updateAndGet(items => if (items.contains(movieId)) items else items :+ movieId)
        Ok(Json.obj("message" -> "Movie added to cart"))
      case None =>
        BadRequest(Json.obj("message" -> "movieId is required"))
    }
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
    cart.updateAndGet(items => items.filterNot(_ == movieID))
    Ok(Json.obj("message" -> "Movie removed from cart"))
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
    cart.set(Nil)
    Ok(Json.obj("message" -> "Cart cleared successfully"))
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
    try
      request.body.asJson.flatMap(parsePayment) match {
        case Some(payment)
            if cartModel.validateCard(
              payment.customerId,
              payment.firstName,
              payment.lastName,
              payment.cardNumber,
              payment.expiration
            ) =>
          cartModel.recordSales(payment.customerId, payment.items)
          cart.set(Nil)
          Ok(Json.obj("message" -> "Checkout successful"))
        case _ =>
          BadRequest(Json.obj("success" -> false, "error" -> "Invalid payment information"))
      }
    catch {
      case NonFatal(error) =>
        logger.error("Checkout failed", error)
        InternalServerError(Json.obj("success" -> false, "error" -> "Internal server error"))
    }
  }

  // --------------------------------------HELPER FUNCTIONS-------------------------------------------------------

  /** The payment information sent by the checkout request. */
  private case class Payment(
    customerId: Int,
    firstName: String,
    lastName: String,
    cardNumber: String,
    expiration: String,
    items: List[String]
  )

  /** Reads the payment from the request body. Returns None if the customer ID is missing, or the first name, last name,
    * card number or expiration is missing or empty.
    */
  private def parsePayment(json: JsValue): Option[Payment] = {
    def text(field: String): Option[String] = (json \ field).asOpt[String].filter(_.trim.nonEmpty)

    for {
      customerId <- (json \ "customerId").asOpt[Int]
      firstName  <- text("firstName")
      lastName   <- text("lastName")
      cardNumber <- text("cardNumber")
      expiration <- text("expiration")
    } yield Payment(
      customerId,
      firstName,
      lastName,
      cardNumber,
      expiration,
      (json \ "items").asOpt[List[String]].getOrElse(Nil)
    )
  }

}
