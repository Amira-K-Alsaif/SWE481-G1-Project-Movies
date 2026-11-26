package integration

import java.sql.{Connection, DriverManager}
import org.apache.pekko.stream.Materializer
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerTest
import play.api.Application
import play.api.libs.json.{JsObject, Json}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import support.{TestApp, TestSession}

/** Integration test of POST /api/v1/cart/checkout over HTTP with the real PostgreSQL database (Phase 3).
  *
  * The request goes through route, CartController, CartModel and jOOQ to the real database (DB_URL, DB_USER and
  * DB_PASSWORD, as in CI). The values come from DB/data-loading.sql: the credit card 490001 (James Brown, expires
  * 2007-09-20) belongs to the customer 490001, and the movies tt0399582 and tt0424041 exist. The sales written by a
  * test are deleted at the end of the test.
  *
  * Until Phase 4 the endpoint answers 501, so the tests fail with "501 was not equal to 200" or "501 was not equal to
  * 400".
  */
class CartCheckoutRealDatabaseSpec extends PlaySpec with GuiceOneAppPerTest with BeforeAndAfterAll {
  implicit def mat: Materializer = app.materializer

  private var connection: Connection = _

  override def beforeAll(): Unit = {
    val env = sys.env
    connection = DriverManager.getConnection(env("DB_URL"), env("DB_USER"), env("DB_PASSWORD"))
  }

  override def afterAll(): Unit = if (connection != null) connection.close()

  override def fakeApplication(): Application =
    TestApp.build(DSL.using(connection, SQLDialect.POSTGRES))

  private val payment: JsObject = Json.obj(
    "customerId" -> 490001,
    "firstName"  -> "James",
    "lastName"   -> "Brown",
    "cardNumber" -> "490001",
    "expiration" -> "2007-09-20",
    "items"      -> Json.arr("tt0399582", "tt0424041")
  )

  private def queryInt(sql: String, params: Int*): Int = {
    val statement = connection.prepareStatement(sql)
    try {
      params.zipWithIndex.foreach { case (value, index) => statement.setInt(index + 1, value) }
      val rows = statement.executeQuery()
      rows.next()
      rows.getInt(1)
    } finally statement.close()
  }

  private def salesOf(customerId: Int): Int = queryInt("SELECT COUNT(*) FROM sales WHERE customerId = ?", customerId)

  private def lastSaleId(): Int = queryInt("SELECT COALESCE(MAX(id), 0) FROM sales")

  private def deleteSalesAfter(id: Int): Unit = {
    val statement = connection.prepareStatement("DELETE FROM sales WHERE id > ?")
    try {
      statement.setInt(1, id)
      statement.executeUpdate()
      ()
    } finally statement.close()
  }

  /** Checkout as customer 490001 (James Brown), the owner of the credit card 490001. */
  private def checkout(body: JsObject) =
    route(
      app,
      FakeRequest(POST, "/api/v1/cart/checkout").withJsonBody(body).withCookies(TestSession.customer(app, id = 490001))
    ).get

  "POST /api/v1/cart/checkout with the real database" should {
    "return 200 and record one sale per movie when the card exists" in {
      val lastId = lastSaleId()
      val before = salesOf(490001)
      try {
        val result = checkout(payment)
        status(result) mustBe OK
        contentAsString(result) must include("Checkout successful")
        salesOf(490001) mustBe before + 2
      } finally deleteSalesAfter(lastId)
    }

    "return 400 and record nothing when the card does not exist" in {
      val lastId = lastSaleId()
      val before = salesOf(490001)
      try {
        val wrong  = payment ++ Json.obj("cardNumber" -> "0000000000000000")
        val result = checkout(wrong)
        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "error").as[String] mustBe "Invalid payment information"
        salesOf(490001) mustBe before
      } finally deleteSalesAfter(lastId)
    }
  }
}
