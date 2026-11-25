package auth

import play.api.Logger
import play.api.mvc.RequestHeader

/** The security events of the backend: logins, failed logins, logouts and refused requests.
  *
  * They are written by the logger named `audit`, so they appear in the log with that name. A password or a session id
  * is never written. Values that come from the request are cleaned with [[sanitize]] first, so a user cannot add fake
  * lines to the log.
  */
object AuditLog {

  private val logger = Logger("audit")

  private val MaxLength = 100

  private def who(role: String, user: String): String = s"role=$role user=${sanitize(user)}"

  def loginSucceeded(role: String, user: String): Unit = logger.info(s"Login succeeded: ${who(role, user)}")

  def loginFailed(role: String, user: String): Unit = logger.warn(s"Login failed: ${who(role, user)}")

  def logout(role: String, user: String): Unit = logger.info(s"Logout: ${who(role, user)}")

  def accessRefused(request: RequestHeader, status: Int): Unit =
    logger.warn(s"Access refused: status=$status ${request.method} ${sanitize(request.path)}")

  /** Replaces control characters (line breaks, tabs) with `_` and keeps at most 100 characters. */
  def sanitize(value: String): String = value.replaceAll("\\p{Cntrl}", "_").take(MaxLength)
}
