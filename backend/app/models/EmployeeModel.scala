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

  /** Lists every table with its columns and types (dashboard metadata). Returns table name -> list
    * of (column name, column type). TODO (Phase 4): SELECT table_name, column_name, data_type FROM
    * information_schema.columns WHERE table_schema = 'public' ORDER BY table_name, ordinal_position
    */
  def findTablesMetadata(): Map[String, Seq[(String, String)]] = ???
}
