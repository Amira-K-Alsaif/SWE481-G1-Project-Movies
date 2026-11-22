package unit.auth

import auth.{CustomerPrincipal, EmployeePrincipal, SessionStore}
import java.util.concurrent.{Callable, Executors, TimeUnit}
import org.scalatestplus.play.PlaySpec
import play.api.Configuration
import scala.jdk.CollectionConverters._

/** Unit tests of the in-memory session store: id format, lookup, removal, idle expiry, sweep and thread safety. */
class SessionStoreSpec extends PlaySpec {

  private def store(idleTimeout: String = "30 minutes"): SessionStore =
    new SessionStore(Configuration("app.session.idleTimeout" -> idleTimeout))

  private val customer = CustomerPrincipal(490001, "jbrown@ics185.edu")

  "SessionStore.create" must {
    "give a 43-character Base64-URL id (32 random bytes) that holds no customer data" in {
      val id = store().create(customer)
      id must fullyMatch regex "[A-Za-z0-9_-]{43}"
      id must not include "490001"
      id must not include "jbrown"
    }

    "give a different id every time" in {
      val s   = store()
      val ids = (1 to 1000).map(_ => s.create(customer))
      ids.distinct.size mustBe 1000
    }
  }

  "SessionStore.get" must {
    "return the principal of a live session" in {
      val s = store()
      s.get(s.create(customer)) mustBe Some(customer)
      s.get(s.create(EmployeePrincipal("classta@email.edu"))) mustBe Some(EmployeePrincipal("classta@email.edu"))
    }

    "return None for an unknown, empty or tampered id" in {
      val s  = store()
      val id = s.create(customer)
      s.get("unknown") mustBe None
      s.get("") mustBe None
      s.get(id.dropRight(1) + (if (id.last == 'A') "B" else "A")) mustBe None
    }

    "return None after remove" in {
      val s  = store()
      val id = s.create(customer)
      s.remove(id)
      s.get(id) mustBe None
    }

    "return None once the session was idle longer than the timeout, and drop it" in {
      val s  = store("200 millis")
      val id = s.create(customer)
      Thread.sleep(400)
      s.get(id) mustBe None
      s.size mustBe 0
    }

    "keep a session alive while it is used within the timeout" in {
      val s  = store("400 millis")
      val id = s.create(customer)
      (1 to 5).foreach { _ =>
        Thread.sleep(150)
        s.get(id) mustBe Some(customer)
      }
    }
  }

  "SessionStore sweep" must {
    "remove expired sessions that are never looked up again when a new session starts" in {
      val s = store("100 millis")
      (1 to 10).foreach(_ => s.create(customer))
      Thread.sleep(300)
      s.create(customer)
      s.size mustBe 1
    }
  }

  "SessionStore under concurrent use" must {
    "keep every session of 50 threads creating, reading and removing at the same time" in {
      val s    = store()
      val pool = Executors.newFixedThreadPool(50)
      try {
        val tasks = (1 to 50).map { n =>
          new Callable[Boolean] {
            def call(): Boolean = {
              val principal = CustomerPrincipal(n, s"c$n@example.com")
              val id        = s.create(principal)
              val read      = (1 to 100).forall(_ => s.get(id).contains(principal))
              val temporary = s.create(principal)
              s.remove(temporary)
              read && s.get(temporary).isEmpty
            }
          }
        }
        val results = pool.invokeAll(tasks.asJava, 30, TimeUnit.SECONDS).asScala.map(_.get())
        results.forall(identity) mustBe true
        s.size mustBe 50
      } finally pool.shutdownNow()
    }
  }
}
