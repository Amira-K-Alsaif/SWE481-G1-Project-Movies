package models

import play.api.libs.json._
import generated.tables.pojos._

/** JSON converters for the jOOQ-generated POJOs. Use with: import models.JsonFormats._ */
object JsonFormats {
  // jOOQ POJOs use Java boxed types; teach Play JSON how to read/write them.
  implicit val javaIntegerFormat: Format[java.lang.Integer] =
    Format(Reads.of[Int].map(Int.box), Writes(i => JsNumber(i.intValue)))
  implicit val javaDoubleFormat: Format[java.lang.Double] =
    Format(Reads.of[Double].map(Double.box), Writes(d => JsNumber(BigDecimal(d.doubleValue))))

  implicit val moviesFormat: OFormat[Movies]           = Json.format[Movies]
  implicit val starsFormat: OFormat[Stars]             = Json.format[Stars]
  implicit val genresFormat: OFormat[Genres]           = Json.format[Genres]
  implicit val ratingsFormat: OFormat[Ratings]         = Json.format[Ratings]
  implicit val customersFormat: OFormat[Customers]     = Json.format[Customers]
  implicit val employeesFormat: OFormat[Employees]     = Json.format[Employees]
  implicit val creditcardsFormat: OFormat[Creditcards] = Json.format[Creditcards]
  implicit val salesFormat: OFormat[Sales]             = Json.format[Sales]
}
