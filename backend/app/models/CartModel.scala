package models

import javax.inject._

/** Shopping cart of the current session. The cart has no database table: it is kept on the server
  * per session (movieId -> quantity).
  */
@Singleton
class CartModel @Inject() () {

  /** Returns the cart items of a session (movieId -> quantity). TODO (Phase 4): read the cart
    * stored for this session id
    */
  def getItems(sessionId: String): Map[String, Int] = ???

  /** Adds a movie to the cart, or adds to its quantity if it is already there. TODO (Phase 4):
    * update the cart stored for this session id
    */
  def addItem(sessionId: String, movieId: String, quantity: Int): Map[String, Int] = ???

  /** Sets the quantity of a movie in the cart (increase or decrease). TODO (Phase 4): update the
    * cart stored for this session id
    */
  def updateQuantity(sessionId: String, movieId: String, quantity: Int): Map[String, Int] = ???

  /** Removes a movie from the cart. TODO (Phase 4): update the cart stored for this session id
    */
  def removeItem(sessionId: String, movieId: String): Map[String, Int] = ???

  /** Empties the cart (after a successful checkout). TODO (Phase 4): clear the cart stored for this
    * session id
    */
  def clear(sessionId: String): Unit = ???
}
