package auth

/** Who a server-side session belongs to. The session store keeps one of these per session id. */
sealed trait Principal

/** A logged-in customer: the id and email of their row in `customers`. */
final case class CustomerPrincipal(id: Int, email: String) extends Principal

/** A logged-in employee: the email of their row in `employees`. */
final case class EmployeePrincipal(email: String) extends Principal
