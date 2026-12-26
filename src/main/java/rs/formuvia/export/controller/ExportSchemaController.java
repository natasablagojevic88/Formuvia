package rs.formuvia.export.controller;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.export.dto.ChooseRoutineDTO;
import rs.formuvia.export.service.ExportSchemaService;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;
import rs.formuvia.utils.RoleList;

@Path("")
@Tag(name = "Schema export", description = "Taking out what was built in the application, without the records entered in it, as one JSON file. Requires a valid session and the admin role.")
public class ExportSchemaController {

	@Inject
	private ExportSchemaService exportSchemaService;

	@POST
	@Produces(MediaType.APPLICATION_OCTET_STREAM)
	@Consumes(MediaType.APPLICATION_JSON)
	@Path(ApiRoute.exportSchema)
	@RolesAllowed(RoleList.ADMIN)
	@Operation(summary = "Export the schema", description = "Builds one JSON file with the roles, the tables defined through the model with their columns, conditions, Jasper documents, procedures and triggers, the report groups, reports and their parameters, the jobs with their schedule, the mail and RabbitMQ servers they use, and the translations. Jasper files are inside the JSON as Base64. The functions and procedures the model uses are in the file by themselves; others of the database are added by sending them in the body, as the list of functions returned them. The records of the tables, the users, the processes, the REST API and webhook keys and the RabbitMQ links of the tables are not exported. The file describes the whole installation, including the passwords of its mail and RabbitMQ servers, so it is to be kept like a backup of the database. The file name is returned in the Content-Disposition header.", requestBody = @RequestBody(description = "Functions and procedures to add to the ones the model uses, an empty list for none", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, array = @ArraySchema(schema = @Schema(implementation = ChooseRoutineDTO.class)))), responses = {
			@ApiResponse(responseCode = "200", description = "JSON file, with the file name in the Content-Disposition header", content = @Content(mediaType = MediaType.APPLICATION_OCTET_STREAM, schema = @Schema(type = "string", format = "binary"))),
			@ApiResponse(responseCode = "400", description = "A Jasper file is missing on the disk, or a function or procedure used by a table or sent in the body is missing in the database", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session, the access token cookie is removed", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getExportSchema(List<ChooseRoutineDTO> additionalRoutines) {

		return exportSchemaService.getExportSchema(additionalRoutines);
	}

	@GET
	@Produces(MediaType.APPLICATION_JSON)
	@Path(ApiRoute.exportSchemaRoutines)
	@RolesAllowed(RoleList.ADMIN)
	@Operation(summary = "List the functions and procedures for the export", description = "Returns every function and procedure of the current schema of the database, sorted by name, so the administrator can choose which of them go into the export. Each entry carries the name, the type (FUNCTION or PROCEDURE) and used, which is true when the model already uses it: as the function a column calls when its value changes, as a procedure of a table or as the function of a trigger. The functions Formuvia makes itself and the ones that belong to an extension are left out.", responses = {
			@ApiResponse(responseCode = "200", description = "Functions and procedures, an empty list when there are none", content = @Content(mediaType = MediaType.APPLICATION_JSON, array = @ArraySchema(schema = @Schema(implementation = ChooseRoutineDTO.class)))),
			@ApiResponse(responseCode = "400", description = "The model uses a function or procedure that is missing in the database", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session, the access token cookie is removed", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getExportRoutines() {
		return Response.ok(this.exportSchemaService.getExportRoutines()).build();
	}

	@POST
	@Produces(MediaType.APPLICATION_JSON)
	@Consumes(MediaType.APPLICATION_JSON)
	@Path(ApiRoute.importSchema)
	@RolesAllowed(RoleList.ADMIN)
	@Operation(summary = "Import the schema", description = "Builds everything from a file made by the export of the schema: roles, tables, reports, jobs, mail and RabbitMQ servers, translations and the functions and procedures. The file is uploaded first with POST /file-upload, and its identifier is sent here. The import is meant for a new installation in which nothing was built yet, and the schema of its database must have the same name as the one the file comes from. Roles that already exist, by their code, are kept and used. Everything gets a new identifier.", responses = {
			@ApiResponse(responseCode = "204", description = "The schema is imported"),
			@ApiResponse(responseCode = "400", description = "The schema has another name, the uploaded file is missing or belongs to another user, or a part could not be imported; the message says which part, which record and why", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session, the access token cookie is removed", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getImportSchema(
			@Parameter(description = "Identifier the upload of the file returned") @PathParam("fileTemplateId") UUID fileTemplateId) {
		this.exportSchemaService.getImportSchema(fileTemplateId);
		return Response.noContent().build();
	}
}
