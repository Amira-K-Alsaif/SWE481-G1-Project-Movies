package controllers

import java.util.concurrent.ConcurrentHashMap
import javax.inject._
import play.api.Logger
import play.api.mvc._
import play.api.libs.json._
import auth.CustomerAction
import models.CartModel
import scala.util.control.NonFatal

/** Controller for cart actions: view, add, remove, clear, and checkout. Every action needs a customer session (401
  * without one) and works on the cart of that customer.
  */
@Singleton
class CartController @Inject() (
  val controllerComponents: ControllerComponents,
  cartModel: CartModel,
  customerAction: CustomerAction
) extends BaseController {

  /** The movie IDs in the cart of each customer (by customer id), in the order they were added. The carts are kept in
    * the server's memory, so each logged-in customer only sees their own cart. `compute` changes one cart atomically,
    * so concurrent requests of a customer do not lose each other's changes.
    */
  private val carts = new ConcurrentHashMap[Int, List[String]]()

  /** The cart of the customer (empty when nothing was added). */
  private def cartOf(customerId: Int): List[String] = carts.getOrDefault(customerId, Nil)

  /** Changes the cart of the customer in one atomic step. */
  private def updateCart(customerId: Int)(change: List[String] => List[String]): Unit = {
    carts.compute(customerId, (_, items) => change(Option(items).getOrElse(Nil)))
    ()
  }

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
  def view() = customerAction { implicit request =>
    val movieIds = cartOf(request.customerId)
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
  def add() = customerAction { implicit request =>
    request.body.asJson.flatMap(json => (json \ "movieId").asOpt[String]).filter(_.trim.nonEmpty) match {
      case Some(movieId) =>
        updateCart(request.customerId)(items => if (items.contains(movieId)) items else items :+ movieId)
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
  def delete(movieID: String) = customerAction { implicit request =>
    updateCart(request.customerId)(items => items.filterNot(_ == movieID))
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
  def clear() = customerAction { implicit request =>
    carts.remove(request.customerId)
    Ok(Json.obj("message" -> "Cart cleared successfully"))
  }

  /** Checkout
    *
    * Logic:
    *   - Validates the given payment information for the customer of the session
    *   - Records a sale for each cart item and clears the cart on success
    *
    * @request
    *   POST /api/v1/cart/checkout
    * @body
    *   { "firstName": "John", "lastName": "Doe", "cardNumber": "4111111111111111", "expiration": "2027-01-01", "items":
    *   [ "tt1375666", "tt0468569" ] } (the customer is the one of the session: a "customerId" in the body is ignored)
    * @return
    *   200 { "message": "Checkout successful" } 400 { "success": false, "error": "Invalid payment information" }
    */
  def checkout() = customerAction { implicit request =>
    try
      request.body.asJson.flatMap(parsePayment) match {
        case Some(payment)
            if cartModel.validateCard(
              request.customerId,
              payment.firstName,
              payment.lastName,
              payment.cardNumber,
              payment.expiration
            ) =>
          cartModel.recordSales(request.customerId, payment.items)
          carts.remove(request.customerId)
          logger.info(s"Checkout done: customer=${request.customerId} movies=${payment.items.size}")
          Ok(Json.obj("message" -> "Checkout successful"))
        case _ =>
          logger.warn(s"Checkout refused, invalid payment information: customer=${request.customerId}")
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
    firstName: String,
    lastName: String,
    cardNumber: String,
    expiration: String,
    items: List[String]
  )

  /** Reads the payment from the request body. Returns None if the first name, last name, card number or expiration is
    * missing or empty. The customer is not read from the body: it is the customer of the session.
    */
  private def parsePayment(json: JsValue): Option[Payment] = {
    def text(field: String): Option[String] = (json \ field).asOpt[String].filter(_.trim.nonEmpty)

    for {
      firstName  <- text("firstName")
      lastName   <- text("lastName")
      cardNumber <- text("cardNumber")
      expiration <- text("expiration")
    } yield Payment(
      firstName,
      lastName,
      cardNumber,
      expiration,
      (json \ "items").asOpt[List[String]].getOrElse(Nil)
    )
  }

}
