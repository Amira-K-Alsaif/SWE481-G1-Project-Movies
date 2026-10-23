package modules

import com.google.inject.{AbstractModule, Provides, Singleton}
import org.jooq.{DSLContext, SQLDialect}
import org.jooq.impl.{DSL, DataSourceConnectionProvider, DefaultConfiguration, ThreadLocalTransactionProvider}
import play.api.db.Database

class DatabaseModule extends AbstractModule {
  override def configure(): Unit = ()

  /** Uses the connection pool so requests can run at the same time. Inside a transaction, all queries on the same
    * thread share its connection, so a rollback undoes them all.
    */
  @Provides @Singleton
  def provideDSLContext(db: Database): DSLContext = {
    val connections = new DataSourceConnectionProvider(db.dataSource)
    DSL.using(
      new DefaultConfiguration()
        .set(connections)
        .set(new ThreadLocalTransactionProvider(connections))
        .set(SQLDialect.POSTGRES)
    )
  }
}
