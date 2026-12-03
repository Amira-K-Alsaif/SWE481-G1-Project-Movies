name         := """backend"""
organization := "ksu.edu.sa"

version := "1.0-SNAPSHOT"

// Play logs with Log4J (conf/log4j2.xml) instead of its default Logback
lazy val root = (project in file(".")).enablePlugins(PlayScala).disablePlugins(PlayLogback)

scalaVersion := "2.13.18"

libraryDependencies += guice
libraryDependencies += "org.scalatestplus.play" %% "scalatestplus-play" % "7.0.2" % Test
libraryDependencies ++= Seq(
  "org.jooq"       % "jooq"         % "3.16.23",
  "org.jooq"       % "jooq-codegen" % "3.16.23",
  "org.jooq"       % "jooq-meta"    % "3.16.23",
  "org.postgresql" % "postgresql"   % "42.7.3"
)

libraryDependencies += jdbc

val log4jVersion = "2.24.3"

libraryDependencies ++= Seq(
  "org.apache.logging.log4j" % "log4j-core"        % log4jVersion,
  "org.apache.logging.log4j" % "log4j-slf4j2-impl" % log4jVersion
)

// Another library brings Logback, so it is removed and Log4J is the only logging backend
excludeDependencies ++= Seq(
  ExclusionRule("ch.qos.logback", "logback-classic"),
  ExclusionRule("ch.qos.logback", "logback-core")
)

Test / parallelExecution := false

// HTTPS for `sbt run` (see README, "Phase 6: HTTPS"). When HTTPS_KEYSTORE_PATH is set (in the environment or in
// backend/.env), the backend serves only https://localhost:$HTTPS_PORT (default 9443) and plain HTTP is turned off.
// Without it, `sbt run` serves http://localhost:9000 as before. The values are read here because the dev server starts
// before conf/application.conf is loaded, and sbt-dotenv fills the environment only after the build is loaded.
PlayKeys.devSettings ++= {
  val envFile = baseDirectory.value / ".env"
  val fromFile: Map[String, String] =
    if (envFile.exists)
      IO.readLines(envFile)
        .map(_.trim)
        .filter(line => line.nonEmpty && !line.startsWith("#") && line.contains("="))
        .map { line =>
          val (key, value) = line.splitAt(line.indexOf('='))
          key.trim -> value.drop(1).trim
        }
        .toMap
    else Map.empty
  def setting(name: String): Option[String] = sys.env.get(name).orElse(fromFile.get(name)).filter(_.nonEmpty)

  setting("HTTPS_KEYSTORE_PATH") match {
    case Some(path) =>
      val keystore = {
        val file = new File(path)
        if (file.isAbsolute) file else baseDirectory.value / path
      }
      Seq(
        "play.server.http.port"               -> "disabled",
        "play.server.https.port"              -> setting("HTTPS_PORT").getOrElse("9443"),
        "play.server.https.keyStore.path"     -> keystore.getCanonicalPath,
        "play.server.https.keyStore.type"     -> setting("HTTPS_KEYSTORE_TYPE").getOrElse("PKCS12"),
        "play.server.https.keyStore.password" -> setting("HTTPS_KEYSTORE_PASSWORD").getOrElse("")
      )
    case None => Seq.empty
  }
}

lazy val jooqCodegen = taskKey[Unit]("Run jOOQ codegen")

jooqCodegen := {
  val cp   = (Compile / dependencyClasspath).value.files
  val base = baseDirectory.value.getAbsolutePath
  val loader = new java.net.URLClassLoader(
    cp.map(_.toURI.toURL).toArray,
    ClassLoader.getSystemClassLoader
  )

  val appConf = com.typesafe.config.ConfigFactory
    .parseFile(new java.io.File(s"$base/conf/application.conf"))
    .resolve()

  def confRequired(path: String): String =
    if (appConf.hasPath(path)) appConf.getString(path)
    else sys.error(s"Missing '$path' in conf/application.conf. Set DB_URL, DB_USER and DB_PASSWORD in backend/.env")

  val dbUrl      = confRequired("db.default.url")
  val dbUser     = confRequired("db.default.username")
  val dbPassword = confRequired("db.default.password")

  val xml = s"""
    <configuration>
      <jdbc>
        <driver>org.postgresql.Driver</driver>
        <url>$dbUrl</url>
        <user>$dbUser</user>
        <password>$dbPassword</password>
      </jdbc>
      <generator>
        <generate>
          <pojos>true</pojos>
        </generate>
        <database>
          <name>org.jooq.meta.postgres.PostgresDatabase</name>
          <inputSchema>public</inputSchema>
          <includes>.*</includes>
        </database>
        <target>
          <packageName>models.generated</packageName>
          <directory>$base/app</directory>
        </target>
      </generator>
    </configuration>
  """
  val genClass = loader.loadClass("org.jooq.codegen.GenerationTool")
  val method   = genClass.getMethod("generate", classOf[String])
  method.invoke(null, xml)
}
