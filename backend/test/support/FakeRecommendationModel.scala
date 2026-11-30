package support

import models._
import scala.collection.mutable.ListBuffer

/** An in-memory RecommendationModel for controller unit tests. It answers with a fixed list of movies and records every
  * call, so a test can check what the controller asked for. With `failing` every call throws, as when the database is
  * down. No database is involved: the DSLContext and the MovieModel are never used.
  */
class FakeRecommendationModel(recommended: List[MovieDetail] = Nil, failing: Boolean = false)
    extends RecommendationModel(null, null) {

  /** Every call received, in order. */
  val calls: ListBuffer[Call] = ListBuffer.empty[Call]

  private def fail(): Unit = if (failing) throw new RuntimeException("simulated DB failure")

  override def recordView(customerId: Int, movieId: String): Unit = {
    calls += Call("recordView", List(customerId, movieId))
    fail()
  }

  override def recommendationsFor(customerId: Int, limit: Int): List[MovieDetail] = {
    calls += Call("recommendationsFor", List(customerId, limit))
    fail()
    recommended.take(limit)
  }
}
