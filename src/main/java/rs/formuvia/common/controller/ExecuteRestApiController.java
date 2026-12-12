package rs.formuvia.common.controller;

import java.util.LinkedHashMap;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.enums.TrackAction;
import rs.formuvia.common.service.ExecuteRestApiService;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;

@Path("")
@Tag(name = "REST API", description = "Reading the answer of a JSON report, or adding, changing and deleting a record of a table, from outside the application. It is not reached with a session: the caller proves itself with the key, in the Authorization header. The keys are made under 'REST API keys'.")
public class ExecuteRestApiController {

	@Inject
	private ExecuteRestApiService executeRestApiService;

	@POST
	@Path(ApiRoute.executeRestApi)
	@Consumes(MediaType.APPLICATION_JSON)
	@Produces(MediaType.APPLICATION_JSON)
	@Operation(summary = "Read a JSON report or add a record by its key", description = "What the call does depends on the key. A key of a report runs that JSON report and returns its answer as it is, the same as the preview of that report in the application; the body is a JSON object with the parameters of the report, the code of the parameter as the name and its value, written as text, as the value, and parameters that are not sent are empty. A key of a table adds the body to that table as a new record, the same as saving the form in the application, and returns the record as it was stored, with every column; the key must be allowed to add records (canInsert), and a body with an id is refused, because a record is changed with PUT. The body is a JSON object with the code of the column as the name and its value, written as text, as the value. A record of a table under another table needs the parent record in parent. Required columns and the conditions of the columns are checked as in the form, and a file column cannot be filled this way, because a file is uploaded only with a session. The identifier in the path is the identifier of the key, not of the report or the table. The key goes in the header, as 'Authorization: Bearer <key>', and a key that carries a certificate also needs the call to come with that certificate, proved with its private key in the TLS handshake (the same check as the webhook; behind a proxy the certificate comes in the header named in webhook.cert.header). The roles of the report or of the table are not checked, because no user is logged in; the key itself is the permission. The history of a written record has no user, only the address of the caller.", requestBody = @RequestBody(description = "For a report, its parameters; for a table, the record: the code and the value", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(type = "object", example = "{\"date_from\": \"2026-01-01\"}"))), responses = {
			@ApiResponse(responseCode = "200", description = "For a report, its answer, the JSON value the query returned; for a table, the record as it was stored", content = @Content(mediaType = MediaType.APPLICATION_JSON)),
			@ApiResponse(responseCode = "401", description = "No key with that identifier, the Authorization header is missing or is not a Bearer header, the key is not the key with that identifier, or the key carries a certificate and the call did not come with it. The answer is the same in every case", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "400", description = "A value is of the wrong type; for a report, it gave no row, more than one row or a value that is not JSON; for a table, the key may not add records, there is no body, the body has an id, or a required column is empty", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getExecuteRestApi(LinkedHashMap<String, Object> body,
			@Parameter(description = "Identifier of the key, as it stands in the address the user copied", required = true) @PathParam("id") UUID id) {
		return executeRestApiService.getExecuteRestApi(id, body, TrackAction.INSERT, null);
	}

	@PUT
	@Path(ApiRoute.executeRestApi)
	@Consumes(MediaType.APPLICATION_JSON)
	@Produces(MediaType.APPLICATION_JSON)
	@Operation(summary = "Change a record by the key of a table", description = "Changes the record whose id is in the body, in the table the key belongs to, the same as saving the form in the application, and returns the record as it was stored, with every column. The key must be allowed to change records (canUpdate); the key of a report cannot do it. The body has the id and only the columns that change: the code of the column with its value, written as text. A column not sent keeps the value it has, a file column too, and a column sent as null becomes empty. The parent of a record under another table stays as it is. Required columns and the conditions of the columns are checked as in the form; a record with a process still running cannot be changed, and a file column cannot be filled this way. "
			+ "The identifier in the path is the identifier of the key. The key goes in the header, as 'Authorization: Bearer <key>', and a key that carries a certificate also needs the call to come with that certificate, as for the call that adds a record. The roles of the table are not checked; the key itself is the permission.", requestBody = @RequestBody(description = "The id of the record and the columns that change: the code and the value", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(type = "object", example = "{\"id\": \"0193f1c2-7a4b-7c3d-9e8f-123456789abc\", \"name\": \"Example\"}"))), responses = {
					@ApiResponse(responseCode = "200", description = "The record as it was stored", content = @Content(mediaType = MediaType.APPLICATION_JSON)),
					@ApiResponse(responseCode = "401", description = "The same answer as for adding a record: no such key, a wrong key, or the certificate is missing", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
					@ApiResponse(responseCode = "400", description = "The key belongs to a report or may not change records, there is no body, the body has no id, no record with that id in the table, a value of the wrong type, a required column is empty, or the record has a process still running", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getExecuteRestApiUodate(LinkedHashMap<String, Object> body,
			@Parameter(description = "Identifier of the key", required = true) @PathParam("id") UUID id) {
		return executeRestApiService.getExecuteRestApi(id, body, TrackAction.UPDATE, null);
	}

	@DELETE
	@Path(ApiRoute.executeRestApiWithId)
	@Operation(summary = "Delete a record by the key of a table", description = "Deletes the record dataId from the table the key belongs to, together with its files, the same as deleting it in the application. The key must be allowed to delete records (canDelete); the key of a report cannot do it. A record with a process still running cannot be deleted. There is no body, and the response body is empty. "
			+ "The identifier in the path is the identifier of the key. The key goes in the header, as 'Authorization: Bearer <key>', and a key that carries a certificate also needs the call to come with that certificate, as for the call that adds a record. The roles of the table are not checked; the key itself is the permission.", responses = {
					@ApiResponse(responseCode = "204", description = "The record was deleted"),
					@ApiResponse(responseCode = "401", description = "The same answer as for adding a record: no such key, a wrong key, or the certificate is missing", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
					@ApiResponse(responseCode = "400", description = "The key belongs to a report or may not delete records, no record with that identifier in the table, or the record has a process still running", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getDelete(
			@Parameter(description = "Identifier of the key", required = true) @PathParam("id") UUID id,
			@Parameter(description = "Identifier of the record to delete", required = true) @PathParam("dataId") UUID dataId) {

		return executeRestApiService.getExecuteRestApi(id, null, TrackAction.DELETE, dataId);
	}
}
