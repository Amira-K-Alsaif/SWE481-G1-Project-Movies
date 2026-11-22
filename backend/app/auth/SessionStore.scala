package auth

import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.{Inject, Singleton}
import play.api.Configuration
import scala.concurrent.duration._

/** The server-side sessions, kept in the memory of the backend.
  *
  * Each session id is 32 random bytes from SecureRandom, encoded as Base64-URL without padding (43 characters). The
  * browser only receives that id in a cookie; who the session belongs to stays here.
  *
  * A session expires after `app.session.idleTimeout` without use. Every lookup checks the expiry and refreshes the last
  * use in one atomic step (ConcurrentHashMap.computeIfPresent), so concurrent requests are safe. Expired sessions that
  * are never looked up again are removed by a sweep that `create` runs at most once per interval.
  *
  * Sessions are lost when the backend restarts, and they are not shared between several backend instances.
  */
@Singleton
class SessionStore @Inject() (config: Configuration) {

  private val idleTimeoutNanos: Long   = config.get[FiniteDuration]("app.session.idleTimeout").toNanos
  private val sweepIntervalNanos: Long = math.min(1.minute.toNanos, idleTimeoutNanos)

  private val random    = new SecureRandom()
  private val encoder   = Base64.getUrlEncoder.withoutPadding()
  private val sessions  = new ConcurrentHashMap[String, SessionStore.Entry]()
  private val lastSweep = new AtomicLong(System.nanoTime())

  /** Starts a session for `principal` and returns its new id. */
  def create(principal: Principal): String = {
    sweepIfDue()
    val entry = SessionStore.Entry(principal, System.nanoTime())
    Iterator
      .continually(newId())
      .find(id => sessions.putIfAbsent(id, entry) == null)
      .get
  }

  /** The principal of a live session, or None when the id is unknown or expired. A live session's last use is set to
    * now; an expired one is removed.
    */
  def get(id: String): Option[Principal] = {
    val now = System.nanoTime()
    Option(
      sessions.computeIfPresent(
        id,
        (_: String, entry: SessionStore.Entry) => if (expired(entry, now)) null else entry.copy(lastSeen = now)
      )
    ).map(_.principal)
  }

  /** Ends a session. Unknown ids are ignored. */
  def remove(id: String): Unit = sessions.remove(id)

  /** The number of sessions held, including expired ones not swept yet. */
  def size: Int = sessions.size

  private def newId(): String = {
    val bytes = new Array[Byte](32)
    random.nextBytes(bytes)
    encoder.encodeToString(bytes)
  }

  private def expired(entry: SessionStore.Entry, now: Long): Boolean = now - entry.lastSeen > idleTimeoutNanos

  private def sweepIfDue(): Unit = {
    val now  = System.nanoTime()
    val last = lastSweep.get()
    if (now - last >= sweepIntervalNanos && lastSweep.compareAndSet(last, now))
      sessions.values.removeIf(entry => expired(entry, now))
  }
}

object SessionStore {

  /** A session: who it belongs to and when it was last used (System.nanoTime). */
  final private case class Entry(principal: Principal, lastSeen: Long)
}
