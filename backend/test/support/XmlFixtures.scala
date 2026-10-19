package support

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import play.api.libs.Files.{SingletonTemporaryFileCreator, TemporaryFile}
import play.api.mvc.MultipartFormData
import play.api.mvc.MultipartFormData.FilePart

/** XML files for POST /api/v1/dashboard/import, in the format of the Stanford movie files that the dashboard asks for
  * (mains243.xml, actors63.xml, casts124.xml):
  *   - mains: <movies><directorfilms><director><dirname/></director><films><film><fid/><t/><year/><cats><cat/></cats>
  *   - actors: <actors><actor><stagename/><dob/></actor></actors>
  *   - casts: <casts><dirfilms><filmc><m><f/><t/><a/></m></filmc></dirfilms></casts>
  *
  * The <fid> of a film is the id of the movie (XmlImportModel.loadExistingMovieIds is used to skip ids that already
  * exist). Every id and name made by these files starts with "P3X" so that tests on the real database can delete
  * exactly what they inserted.
  */
object XmlFixtures {

  private def film(fid: String, title: Option[String], year: String, director: String, cats: String*): String = {
    val t = title.map(v => s"<t>$v</t>").getOrElse("")
    s"""<film><fid>$fid</fid>$t<year>$year</year><dirs><dir><dirn>$director</dirn></dir></dirs>""" +
      s"""<cats>${cats.map(c => s"<cat>$c</cat>").mkString}</cats></film>"""
  }

  private def mains(director: String, films: String*): String =
    s"""<?xml version="1.0" encoding="UTF-8"?>
       |<movies><directorfilms><director><dirid>P3X</dirid><dirname>$director</dirname></director>
       |<films>${films.mkString("\n")}</films></directorfilms></movies>""".stripMargin

  private def actor(name: String, dob: Option[String]): String =
    s"<actor><stagename>$name</stagename>${dob.map(d => s"<dob>$d</dob>").getOrElse("<dob></dob>")}</actor>"

  private def actors(list: String*): String =
    s"""<?xml version="1.0" encoding="UTF-8"?>
       |<actors>${list.mkString("\n")}</actors>""".stripMargin

  private def cast(fid: String, title: String, actor: String): String =
    s"<m><f>$fid</f><t>$title</t><a>$actor</a></m>"

  private def casts(director: String, list: String*): String =
    s"""<?xml version="1.0" encoding="UTF-8"?>
       |<casts><dirfilms><is>$director</is><filmc>${list.mkString("\n")}</filmc></dirfilms></casts>""".stripMargin

  val director = "P3X Director"

  /** 3 new films, 1 film that already exists (tt0416320 "Match Point"), and P3X0001 a second time.
    *   - expected: moviesInserted 3, moviesSkipped 2, genresInserted 1 ("P3X Genre"; "Drama" exists)
    */
  val validMains: String = mains(
    director,
    film("P3X0001", Some("P3X Movie One"), "2001", director, "Drama"),
    film("P3X0002", Some("P3X Movie Two"), "2002", director, "P3X Genre"),
    film("P3X0003", Some("P3X Movie Three"), "2003", director, "Drama"),
    film("tt0416320", Some("Match Point"), "2005", "Woody Allen", "Drama"),
    film("P3X0001", Some("P3X Movie One"), "2001", director, "Drama")
  )

  /** 2 new actors (one without a birth year) and 1 actor that already exists ("Marlon Brando").
    *   - expected: starsInserted 2, starsSkipped 1
    */
  val validActors: String = actors(
    actor("P3X Actor One", Some("1970")),
    actor("P3X Actor Two", None),
    actor("Marlon Brando", Some("1924"))
  )

  /** One actor per new film: 3 star-movie links. */
  val validCasts: String = casts(
    director,
    cast("P3X0001", "P3X Movie One", "P3X Actor One"),
    cast("P3X0002", "P3X Movie Two", "P3X Actor Two"),
    cast("P3X0003", "P3X Movie Three", "Marlon Brando")
  )

  val newMovieIds: Set[String]  = Set("P3X0001", "P3X0002", "P3X0003")
  val newStarNames: Set[String] = Set("P3X Actor One", "P3X Actor Two")
  val newGenreName: String      = "P3X Genre"

  /** Valid XML with two inconsistent films: P3X0004 has no title, P3X0005 has the year "19xx". */
  val inconsistentMains: String = mains(
    director,
    film("P3X0001", Some("P3X Movie One"), "2001", director, "Drama"),
    film("P3X0004", None, "2004", director, "Drama"),
    film("P3X0005", Some("P3X Movie Five"), "19xx", director, "Drama")
  )

  /** One valid actor, and P3X Actor Bad Dob with the birth date "n.a.". */
  val inconsistentActors: String = actors(
    actor("P3X Actor One", Some("1970")),
    actor("P3X Actor Bad Dob", Some("n.a."))
  )

  /** One valid cast line, one with an actor that is in no actors file, and one with a film id that is in no mains file.
    */
  val inconsistentCasts: String = casts(
    director,
    cast("P3X0001", "P3X Movie One", "P3X Actor One"),
    cast("P3X0001", "P3X Movie One", "P3X Actor Missing"),
    cast("P3X9999", "P3X Movie Missing", "P3X Actor One")
  )

  /** Not well-formed: the tags are never closed. */
  val malformed: String = """<?xml version="1.0"?><movies><directorfilms><director><dirname>P3X"""

  /** Not XML at all. */
  val notXml: String = "this is a plain text file, not XML"

  /** XML with an external entity (XXE) that points to a local file. Its content must never reach the database or the
    * answer.
    */
  val xxeMains: String =
    """<?xml version="1.0"?>
      |<!DOCTYPE movies [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
      |<movies><directorfilms><director><dirname>P3X Director</dirname></director><films>
      |<film><fid>P3X0099</fid><t>&xxe;</t><year>2000</year><dirs><dir><dirn>P3X Director</dirn></dir></dirs>
      |<cats><cat>Drama</cat></cats></film></films></directorfilms></movies>""".stripMargin

  /** A large set of files for the stress tests: `movies` new films (ids P3S0000001...), half as many actors, one cast
    * line per film. Every film has the genre "Drama".
    */
  def large(movies: Int): (String, String, String) = {
    val ids    = (1 to movies).map(i => f"P3S$i%07d")
    val actorN = math.max(1, movies / 2)
    val names  = (1 to actorN).map(i => f"P3S Actor $i%07d")
    val m      = mains("P3S Director", ids.map(id => film(id, Some(s"$id Title"), "1999", "P3S Director", "Drama")): _*)
    val a      = actors(names.map(n => actor(n, Some("1980"))): _*)
    val c =
      casts("P3S Director", ids.zipWithIndex.map { case (id, i) => cast(id, s"$id Title", names(i % actorN)) }: _*)
    (m, a, c)
  }

  private def tempFile(content: String, suffix: String): TemporaryFile = {
    val file = SingletonTemporaryFileCreator.create("p3-import", suffix)
    Files.write(file.path, content.getBytes(StandardCharsets.UTF_8))
    file
  }

  /** The multipart form of the import request. A missing value leaves that file out. */
  def form(
    mains: Option[String],
    actors: Option[String],
    casts: Option[String],
    suffix: String = ".xml",
    contentType: String = "text/xml"
  ): MultipartFormData[TemporaryFile] = {
    val files = Seq("mains" -> mains, "actors" -> actors, "casts" -> casts).collect { case (key, Some(content)) =>
      FilePart(key, s"$key$suffix", Some(contentType), tempFile(content, suffix))
    }
    MultipartFormData(Map.empty, files, Nil)
  }

  def validForm: MultipartFormData[TemporaryFile] = form(Some(validMains), Some(validActors), Some(validCasts))

  /** The valid files with every "P3X" id and name changed to `prefix` (3 characters), so that specs running at the same
    * time on the real database never touch each other's rows.
    */
  def validFormWithPrefix(prefix: String): MultipartFormData[TemporaryFile] =
    form(
      Some(validMains.replace("P3X", prefix)),
      Some(validActors.replace("P3X", prefix)),
      Some(validCasts.replace("P3X", prefix))
    )
}
