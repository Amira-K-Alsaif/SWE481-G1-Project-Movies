package unit.controllers

import auth.{EmployeePrincipal, Sessions}
import org.scalatestplus.play.PlaySpec
import play.api.libs.json.Json
import play.api.mvc.Cookie
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.{Await, Future}
import scala.concurrent.duration._
import support._

/** Unit tests of the customer session through the real router and a fake UserModel (no database):
  *   - POST /api/v1/user/login sets an HttpOnly, SameSite=Lax cookie that only holds an opaque id
  *   - GET /api/v1/user/authenticate answers 200 { id, email } for a live customer session, otherwise 401 { "success":
  *     false, "error": "Not authenticated" }
  *   - POST /api/v1/user/logout ends the session on the server and expires the cookie
  */
class UserSessionSpec extends PlaySpec with SessionSteps {

  private val notAuthenticated = Json.obj("success" -> false, "error" -> "Not authenticated")
  private val jbrown           = Json.obj("id" -> 490001, "email" -> "jbrown@ics185.edu")

  private def withApp[T](test: SessionFixture => T): T = SessionFixture.run(new SessionFixture())(test)

  private def mustBeRefused(f: SessionFixture, cookies: Cookie*): Unit = {
    import f.mat
    val result = authenticate(f.client(), cookies: _*)
    withClue(s"authenticate must answer 401, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe UNAUTHORIZED
      Answer.json(result) mustBe notAuthenticated
    }
  }

  "POST /api/v1/user/login" must {
    "set an HttpOnly, SameSite=Lax session cookie on path / that holds only an opaque id" in withApp { f =>
      import f.mat
      val cookie = loginFor(f.client(), Accounts.customer.email, Accounts.customerPassword)
      cookie.value must fullyMatch regex "[A-Za-z0-9_-]{43}"
      Seq("490001", "jbrown", "ics185", "James", "Brown", "keyboard").foreach(text =>
        cookie.value must not include text
      )
      cookie.httpOnly mustBe true
      cookie.sameSite mustBe Some(Cookie.SameSite.Lax)
      cookie.path mustBe "/"
      cookie.secure mustBe false
      cookie.maxAge mustBe None
    }

    "mark the session cookie Secure when the app runs on HTTPS (SESSION_COOKIE_SECURE=true)" in
      SessionFixture.run(new SessionFixture(cookieSecure = true)) { f =>
        import f.mat
        loginFor(f.client(), Accounts.customer.email, Accounts.customerPassword).secure mustBe true
      }

    "not use Play's client-side session cookie" in withApp { f =>
      import f.mat
      val result = f
        .client()
        .requestJson(
          POST,
          "/api/v1/user/login",
          Json.obj("email" -> Accounts.customer.email, "password" -> Accounts.customerPassword)
        )
      result.newSession mustBe None
      result.newCookies.map(_.name) mustBe Seq(Sessions.CustomerCookie)
    }

    "set no cookie when the login is refused" in withApp { f =>
      import f.mat
      val result = f
        .client()
        .requestJson(POST, "/api/v1/user/login", Json.obj("email" -> Accounts.customer.email, "password" -> "wrong"))
      Answer.status(result) mustBe UNAUTHORIZED
      result.newCookies mustBe empty
    }

    "give a new session id on every login and end the session sent with the request" in withApp { f =>
      import f.mat
      val client = f.client()
      val first  = loginFor(client, Accounts.customer.email, Accounts.customerPassword)
      val again = client.send(
        FakeRequest(POST, "/api/v1/user/login")
          .withCookies(first)
          .withJsonBody(Json.obj("email" -> Accounts.customer.email, "password" -> Accounts.customerPassword))
      )
      val second = sessionCookieOf(again)
      second.value must not be first.value
      mustBeRefused(f, first)
      Answer.status(authenticate(client, second)) mustBe OK
    }
  }

  "GET /api/v1/user/authenticate" must {
    "answer 200 { id, email } after login" in withApp { f =>
      import f.mat
      val client = f.client()
      val cookie = loginFor(client, Accounts.customer.email, Accounts.customerPassword)
      val result = authenticate(client, cookie)
      Answer.status(result) mustBe OK
      Answer.json(result) mustBe jbrown
    }

    "answer 401 with no cookie" in withApp(f => mustBeRefused(f))

    "answer 401 for a forged, unknown, empty or tampered session id" in withApp { f =>
      import f.mat
      val real     = loginFor(f.client(), Accounts.customer.email, Accounts.customerPassword).value
      val tampered = real.dropRight(1) + (if (real.last == 'A') "B" else "A")
      Seq("forged", "490001", "jbrown@ics185.edu", "", tampered, real + "x").foreach { id =>
        withClue(s"[$id] ")(mustBeRefused(f, customerCookie(id)))
      }
    }

    "answer 401 once the session expired" in SessionFixture.run(new SessionFixture(idleTimeout = "300 millis")) { f =>
      import f.mat
      val client = f.client()
      val cookie = loginFor(client, Accounts.customer.email, Accounts.customerPassword)
      Answer.status(authenticate(client, cookie)) mustBe OK
      Thread.sleep(600)
      mustBeRefused(f, cookie)
    }

    "refuse an employee session, in either cookie" in withApp { f =>
      val id = f.sessionFor(EmployeePrincipal(Accounts.employee.email))
      mustBeRefused(f, customerCookie(id))
      mustBeRefused(f, employeeCookie(id))
    }

    "keep the sessions of two customers who log in at the same time apart" in withApp { f =>
      import f.mat
      implicit val ec = f.app.actorSystem.dispatcher
      val client      = f.client()
      val logins = Future.sequence((1 to 20).map { n =>
        val (email, password) =
          if (n % 2 == 0) (Accounts.customer.email, Accounts.customerPassword)
          else (SecondCustomer.user.email, SecondCustomer.password)
        Future(email -> loginFor(client, email, password))
      })
      Await.result(logins, 60.seconds).foreach { case (email, cookie) =>
        val result = authenticate(client, cookie)
        Answer.status(result) mustBe OK
        (Answer.json(result) \ "email").as[String] mustBe email
      }
    }
  }

  "CORS" must {
    "allow the configured frontend origin with credentials, and refuse another origin" in withApp { f =>
      import f.mat
      val client  = f.client()
      val allowed = client.send(FakeRequest(GET, userAuthenticate).withHeaders(ORIGIN -> "http://localhost:4200"))
      allowed.header.headers.get(ACCESS_CONTROL_ALLOW_ORIGIN) mustBe Some("http://localhost:4200")
      allowed.header.headers.get(ACCESS_CONTROL_ALLOW_CREDENTIALS) mustBe Some("true")

      val other = client.send(FakeRequest(GET, userAuthenticate).withHeaders(ORIGIN -> "http://evil.example"))
      Answer.status(other) mustBe FORBIDDEN
      other.header.headers.get(ACCESS_CONTROL_ALLOW_ORIGIN) mustBe None
    }
  }

  "POST /api/v1/user/logout" must {
    "end the session on the server and expire the cookie" in withApp { f =>
      import f.mat
      val client = f.client()
      val cookie = loginFor(client, Accounts.customer.email, Accounts.customerPassword)
      val result = logout(client, cookie)
      Answer.status(result) mustBe OK
      Answer.json(result) mustBe Json.obj("success" -> true, "message" -> "Logged out successfully")
      val expired = sessionCookieOf(result)
      expired.value mustBe ""
      expired.maxAge.exists(_ <= 0) mustBe true
      mustBeRefused(f, cookie)
    }

    "answer 200 with no session" in withApp { f =>
      import f.mat
      Answer.status(logout(f.client())) mustBe OK
      Answer.status(logout(f.client(), customerCookie("unknown"))) mustBe OK
    }

    "not end the employee session of the same browser" in withApp { f =>
      import f.mat
      val client   = f.client()
      val employee = f.sessionFor(EmployeePrincipal(Accounts.employee.email))
      val cookie   = loginFor(client, Accounts.customer.email, Accounts.customerPassword)
      logout(client, cookie, employeeCookie(employee))
      f.store.get(employee) mustBe Some(EmployeePrincipal(Accounts.employee.email))
    }
  }
}
