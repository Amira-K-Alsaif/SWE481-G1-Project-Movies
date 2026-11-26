package unit.models

import models.{EmployeeModel, UserModel, XmlImportModel}
import org.jooq.{DSLContext, SQLDialect}
import org.jooq.impl.DSL
import org.jooq.tools.jdbc.{MockConnection, MockDataProvider, MockExecuteContext, MockResult}
import org.scalatestplus.play.PlaySpec
import support.{Accounts, UserDashboardSteps}

/** Unit tests for UserModel, EmployeeModel and XmlImportModel on an empty database.
  *
  * The database is replaced by jOOQ's MockConnection, which answers every query with an empty result. The tests check
  * that nothing is found and that the lists are empty.
  */
class UserDashboardModelsEmptyDatabaseSpec extends PlaySpec with UserDashboardSteps {

  /** A DSLContext whose database answers every query with no rows. */
  private def emptyDatabase: DSLContext = {
    val provider = new MockDataProvider {
      override def execute(ctx: MockExecuteContext): Array[MockResult] =
        Array(new MockResult(0, DSL.using(SQLDialect.POSTGRES).newResult()))
    }
    DSL.using(new MockConnection(provider), SQLDialect.POSTGRES)
  }

  "UserModel on an empty database" must {
    "find no customer, whatever the email and password" in {
      val model = new UserModel(emptyDatabase)
      eachCase(
        "a real customer's email and password" -> (Accounts.customer.email, Accounts.customerPassword),
        "empty email and password"             -> ("", "")
      ) { case (email, password) => model.findByCredentials(email, password) mustBe None }
    }
  }

  "EmployeeModel on an empty database" must {
    "find no employee, whatever the email and password" in {
      val model = new EmployeeModel(emptyDatabase)
      eachCase(
        "the real employee's email and password" -> (Accounts.employee.email, Accounts.employeePassword),
        "empty email and password"               -> ("", "")
      ) { case (email, password) => model.authenticate(email, password) mustBe None }
    }

    "find no employee by email" in {
      new EmployeeModel(emptyDatabase).findByEmail(Accounts.employee.email) mustBe None
    }

    "return no metadata rows" in {
      new EmployeeModel(emptyDatabase).getMetadata() mustBe empty
    }
  }

  "XmlImportModel on an empty database" must {
    "load no existing movie ids" in {
      new XmlImportModel(emptyDatabase).loadExistingMovieIds() mustBe empty
    }

    "load no existing genres" in {
      new XmlImportModel(emptyDatabase).loadExistingGenres() mustBe empty
    }

    "load no existing stars" in {
      new XmlImportModel(emptyDatabase).loadExistingStars() mustBe empty
    }
  }
}
