package logging

import java.io.File
import java.net.URL

import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.core.LoggerContext
import org.apache.logging.log4j.core.config.Configurator
import org.slf4j.{ILoggerFactory, LoggerFactory}
import play.api.{Configuration, Environment, LoggerConfigurator, Mode}

/** Lets Play configure Log4J 2 with `conf/log4j2.xml` (Play only knows Logback by itself).
  *
  * Play finds this class through `conf/logger-configurator.properties`. It matters for `sbt run`: there Log4J is loaded
  * before the application, from a class loader that cannot see `conf/`, so without this class Log4J falls back to its
  * default configuration (errors only, console only) and nothing reaches `logs/fabflix.log`. When the application
  * starts, Play calls [[configure]] with the application's class loader, and Log4J is pointed at `log4j2.xml`.
  */
class Log4J2LoggerConfigurator extends LoggerConfigurator {

  private val ConfigFile = "log4j2.xml"

  override def init(rootPath: File, mode: Mode): Unit =
    configure(
      Map("application.home" -> rootPath.getAbsolutePath),
      Option(getClass.getClassLoader.getResource(ConfigFile))
    )

  override def configure(env: Environment): Unit =
    configure(env, Configuration.empty, Map.empty)

  override def configure(
    env: Environment,
    configuration: Configuration,
    optionalProperties: Map[String, String]
  ): Unit =
    configure(LoggerConfigurator.generateProperties(env, configuration, optionalProperties), env.resource(ConfigFile))

  override def configure(properties: Map[String, String], config: Option[URL]): Unit =
    config.foreach { url =>
      LogManager.getContext(false).asInstanceOf[LoggerContext].setConfigLocation(url.toURI)
    }

  override def loggerFactory: ILoggerFactory = LoggerFactory.getILoggerFactory

  override def shutdown(): Unit =
    Configurator.shutdown(LogManager.getContext(false).asInstanceOf[LoggerContext])
}
