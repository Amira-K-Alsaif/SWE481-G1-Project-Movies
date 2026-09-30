name := """backend"""
organization := "com.swe381"

version := "1.0-SNAPSHOT"

lazy val root = (project in file(".")).enablePlugins(PlayScala)

scalaVersion := "2.13.18"

libraryDependencies += guice
libraryDependencies += jdbc
libraryDependencies += "org.postgresql" % "postgresql" % "42.7.13"
libraryDependencies += "org.jooq" % "jooq" % "3.19.15" // must match jooq-codegen in project/build.sbt
libraryDependencies += "org.scalatestplus.play" %% "scalatestplus-play" % "7.0.2" % Test

// Adds additional packages into Twirl
//TwirlKeys.templateImports += "com.swe381.controllers._"

// Adds additional packages into conf/routes
// play.sbt.routes.RoutesKeys.routesImport += "com.swe381.binders._"

// jOOQ code generation: reads the PostgreSQL schema and generates
// Tables, Records and POJOs (Scala case classes) into app/generated.
// Run after changing DB/database-schema.sql:  sbt jooqGenerate
lazy val jooqGenerate = taskKey[Unit]("Generate jOOQ classes and POJOs from the database schema")

jooqGenerate := {
  import org.jooq.meta.jaxb._

  val config = new Configuration()
    .withJdbc(
      new Jdbc()
        .withDriver("org.postgresql.Driver")
        .withUrl(sys.env("DB_URL"))
        .withUser(sys.env("DB_USER"))
        .withPassword(sys.env("DB_PASSWORD"))
    )
    .withGenerator(
      new Generator()
        .withName("org.jooq.codegen.ScalaGenerator")
        .withDatabase(
          new Database()
            .withName("org.jooq.meta.postgres.PostgresDatabase")
            .withInputSchema("public")
        )
        .withGenerate(
          new Generate()
            .withPojos(true)
            .withPojosAsScalaCaseClasses(true)
            .withRecords(true)
            .withDaos(false)
        )
        .withTarget(
          new Target()
            .withPackageName("generated")
            .withDirectory((baseDirectory.value / "app").getAbsolutePath)
        )
    )

  org.jooq.codegen.GenerationTool.generate(config)
}
