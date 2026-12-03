package unit.logging

import auth.AuditLog
import logging.Log4J2LoggerConfigurator
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.core.LoggerContext
import org.scalatestplus.play.PlaySpec
import org.slf4j.LoggerFactory
import play.api.{Environment, LoggerConfigurator}
import scala.util.Try

/** Unit tests of the logging setup:
  *   - Log4J is the logging backend (not Logback)
  *   - Play finds Log4J2LoggerConfigurator, which points Log4J at conf/log4j2.xml (needed for `sbt run`)
  *   - AuditLog.sanitize removes line breaks and limits the length, so request values cannot forge log lines
  */
class LoggingSetupSpec extends PlaySpec {

  "The logging setup" must {
    "use Log4J as the SLF4J backend" in {
      LoggerFactory.getILoggerFactory.getClass.getName mustBe "org.apache.logging.slf4j.Log4jLoggerFactory"
    }

    "not have Logback on the classpath" in {
      Try(Class.forName("ch.qos.logback.classic.Logger")).isFailure mustBe true
    }

    "let Play find the Log4J configurator (conf/logger-configurator.properties)" in {
      LoggerConfigurator(getClass.getClassLoader).map(_.getClass) mustBe Some(classOf[Log4J2LoggerConfigurator])
    }

    "point Log4J at conf/log4j2.xml, with the console and the file outputs" in {
      new Log4J2LoggerConfigurator().configure(Environment.simple())
      val context = LogManager.getContext(false).asInstanceOf[LoggerContext]
      context.getConfigLocation.toString must endWith("log4j2.xml")
      context.getConfiguration.getAppenders.keySet must contain allOf ("Console", "File")
    }
  }

  "AuditLog.sanitize" must {
    "replace line breaks and tabs with an underscore" in {
      AuditLog.sanitize("a\nb\r\tc") mustBe "a_b__c"
    }

    "keep a normal value unchanged" in {
      AuditLog.sanitize("jbrown@ics185.edu") mustBe "jbrown@ics185.edu"
    }

    "keep at most 100 characters" in {
      AuditLog.sanitize("x" * 500) must have length 100
    }
  }
}
