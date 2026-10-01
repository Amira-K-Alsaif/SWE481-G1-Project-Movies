package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json.Json

@Singleton
class ImportController @Inject() (cc: ControllerComponents) extends AbstractController(cc) {

  /** Starts importing the three XML files from the employee dashboard.
    *
    * Logic:
    *   - Checks that an employee is logged in
    *   - Requires all three files: mains, actors and casts
    *   - Runs the import in the background and returns right away
    *   - The Location header points to the status endpoint
    *
    * @request
    *   POST /api/v1/dashboard/imports (multipart/form-data: mains, actors, casts)
    *
    * @return
    *   202 Accepted { "importId": "imp_1", "status": "processing" }
    * @return
    *   400 Bad Request { "success": false, "error": "mains, actors and casts are required" }
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    * @return
    *   403 Forbidden { "success": false, "error": "Employee access required" }
    * @return
    *   413 Payload Too Large { "success": false, "error": "File too large" }
    */
  def start = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Progress or result of an XML import.
    *
    * Logic:
    *   - Checks that an employee is logged in
    *   - Finds the import by importId
    *   - Returns status and counts: moviesAdded, starsAdded, genresAdded, skipped
    *   - "error" is only included when the status is failed
    *
    * @request
    *   GET /api/v1/dashboard/imports/:importId
    * @param importId
    *   import id (path)
    *
    * @return
    *   200 OK { "importId": "imp_1", "status": "done", "moviesAdded": 120, ... }
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    * @return
    *   403 Forbidden { "success": false, "error": "Employee access required" }
    * @return
    *   404 Not Found { "success": false, "error": "Import not found" }
    */
  def status(importId: String) = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }
}
