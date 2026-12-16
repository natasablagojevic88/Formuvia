package rs.formuvia.common.controller;

import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.dto.TranslationDTO;
import rs.formuvia.common.service.TranslationService;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;
import rs.formuvia.utils.RoleList;

@Path("")
@Tag(name = "Translations", description = "Translations kept in the database: a key and its text in English, Serbian Latin and Serbian Cyrillic. Whenever the application translates a text - the name of a table, a column, a report, a step of a process, the menu, an error - a translation of that key from here wins over the one in the folder of resource.bundle.path and over the one shipped with the application; a language left empty is taken from them. A change is seen at once on every instance of the application. Every endpoint asks for the admin role.")
public class TranslationController {

	@Inject
	private TranslationService translationService;

	@POST
	@Produces(MediaType.APPLICATION_JSON)
	@Consumes(MediaType.APPLICATION_JSON)
	@Path(ApiRoute.translationTable)
	@RolesAllowed(RoleList.ADMIN)
	@Operation(operationId = "getTranslationTable", summary = "One page of the translations", description = "Returns one page of the translations, in the same shape as every other table of the application: the rows, the columns with their translated names, the whole number of rows and what the table itself can do. The page, the filters and the sorting are sent in the body; without a sort the translations come by key.", requestBody = @RequestBody(description = "Page, filters and sorting", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = DatabaseParameter.class))), responses = {
			@ApiResponse(responseCode = "200", description = "One page of the translations", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = DatabaseTable.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "Current user is not an administrator", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getTable(DatabaseParameter databaseParameter) {
		return Response.ok(translationService.getTable(databaseParameter)).build();
	}

	@POST
	@Produces(MediaType.APPLICATION_JSON)
	@Consumes(MediaType.APPLICATION_JSON)
	@Path(ApiRoute.translation)
	@RolesAllowed(RoleList.ADMIN)
	@Operation(operationId = "updateTranslation", summary = "Add or change a translation", description = "Writes a translation: without an identifier it is added, with one the translation of that identifier is changed. The key is required and two translations cannot carry the same key; it is the text exactly as it stands where it is used, for example the name of a column. A language left empty is not translated from here. The answer is the translation as it stands.", requestBody = @RequestBody(description = "The translation; the identifier is empty for a new one", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = TranslationDTO.class))), responses = {
			@ApiResponse(responseCode = "200", description = "The translation as it stands after the write", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = TranslationDTO.class))),
			@ApiResponse(responseCode = "400", description = "The key is missing or taken, or there is no translation with that identifier", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "Current user is not an administrator", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getUpdate(@Valid TranslationDTO translationDTO) {
		return Response.ok(translationService.getUpdate(translationDTO)).build();
	}

	@GET
	@Produces(MediaType.APPLICATION_JSON)
	@Path(ApiRoute.translationId)
	@RolesAllowed(RoleList.ADMIN)
	@Operation(operationId = "getTranslation", summary = "One translation", description = "Returns one translation by its identifier, as the form of the entry asks for it.", responses = {
			@ApiResponse(responseCode = "200", description = "The translation", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = TranslationDTO.class))),
			@ApiResponse(responseCode = "400", description = "No translation with the given identifier", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "Current user is not an administrator", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getTranslation(
			@Parameter(description = "Identifier of the translation", required = true) @PathParam("id") UUID id) {
		return Response.ok(translationService.getTranslation(id)).build();
	}

	@DELETE
	@Path(ApiRoute.translationId)
	@RolesAllowed(RoleList.ADMIN)
	@Operation(operationId = "deleteTranslation", summary = "Delete a translation", description = "Deletes the translation of the given identifier; the key is then translated again from the folder of resource.bundle.path or from the application itself. Nothing is returned.", responses = {
			@ApiResponse(responseCode = "204", description = "The translation has been deleted"),
			@ApiResponse(responseCode = "400", description = "No translation with the given identifier", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "Current user is not an administrator", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getDelete(
			@Parameter(description = "Identifier of the translation", required = true) @PathParam("id") UUID id) {
		translationService.getDelete(id);
		return Response.noContent().build();
	}
}
