// Build-time dependencies for the jooqGenerate task in ../build.sbt
libraryDependencies ++= Seq(
  "org.jooq" % "jooq-codegen" % "3.19.15",
  // 42.7.4 here on purpose: newer drivers break jOOQ 3.19.15 codegen ("key_seq" error).
  // The app itself still uses the driver version in ../build.sbt.
  "org.postgresql" % "postgresql" % "42.7.4"
)
