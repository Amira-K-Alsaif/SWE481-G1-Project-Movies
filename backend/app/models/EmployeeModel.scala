package models

import javax.inject._
import org.jooq.DSLContext
import generated.tables.pojos._

/** Database access for employees (jOOQ). */
@Singleton
class EmployeeModel @Inject() (dsl: DSLContext) {

  /** Finds one employee by email (used by login). TODO (Phase 4): SELECT * FROM employees WHERE
    * email = ?
    */
  def findByEmail(email: String): Option[Employees] = ???
}
