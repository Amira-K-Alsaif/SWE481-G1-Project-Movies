package database

import javax.inject._
import com.google.inject.AbstractModule
import org.jooq.{DSLContext, SQLDialect}
import org.jooq.impl.DSL
import play.api.db.Database

/** Builds one jOOQ DSLContext from Play's database connection pool. */
class DSLContextProvider @Inject() (db: Database) extends Provider[DSLContext] {
  override def get(): DSLContext = DSL.using(db.dataSource, SQLDialect.POSTGRES)
}

/** Tells Play how to inject DSLContext into models. Enabled in conf/application.conf. */
class DatabaseModule extends AbstractModule {
  override def configure(): Unit =
    bind(classOf[DSLContext]).toProvider(classOf[DSLContextProvider]).asEagerSingleton()
}
