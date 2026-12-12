package rs.formuvia.common.controller;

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
import rs.formuvia.common.dto.RestApiDTO;
import rs.formuvia.common.service.RestApiService;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;
import rs.formuvia.utils.RoleList;

@Path("")
@Tag(name = "REST API keys", description = "Keys with which another system, from outside the application, reads the answer of a JSON report or adds, changes and deletes records of a table: the list of the keys of a report or of a table, making a key and taking one away. All endpoints here require a valid session and the admin role. The call that carries the key is in 'REST API' and needs no session, only the key.")
public class RestApiController {

	@Inject
	private RestApiService restApiService;

	@GET
	@Path(ApiRoute.restApiListReports)
	@Produces(MediaType.APPLICATION_JSON)
	@RolesAllowed(RoleList.ADMIN)
	@Operation(summary = "List the keys of a report", description = "Returns all keys of the report with the given identifier as a plain list, without paging, in the order they were made. Every key is in the RestApiDTO format: the key itself in bearerToken (kept as it was made and returned whole, so it can be read again and handed over), description, useCertificate and certificate (Base64 of its DER bytes). A report without keys, or an unknown identifier, gives an empty list.", responses = {
			@ApiResponse(responseCode = "200", description = "Every key of the report; an empty list when it has none", content = @Content(mediaType = MediaType.APPLICATION_JSON, array = @ArraySchema(schema = @Schema(implementation = RestApiDTO.class)))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getListReports(
			@Parameter(description = "Identifier of the report whose keys are returned", required = true) @PathParam("reportId") UUID reportId) {
		return Response.ok(restApiService.getList(reportId, null)).build();
	}

	@GET
	@Path(ApiRoute.restApiListModel)
	@RolesAllowed(RoleList.ADMIN)
	@Produces(MediaType.APPLICATION_JSON)
	@Operation(summary = "List the keys of a table", description = "Returns all keys of the table with the given identifier as a plain list, without paging, in the order they were made, in the same RestApiDTO format as the keys of a report. A table without keys, or an unknown identifier, gives an empty list.", responses = {
			@ApiResponse(responseCode = "200", description = "Every key of the table; an empty list when it has none", content = @Content(mediaType = MediaType.APPLICATION_JSON, array = @ArraySchema(schema = @Schema(implementation = RestApiDTO.class)))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getListModels(
			@Parameter(description = "Identifier of the table whose keys are returned", required = true) @PathParam("modelId") UUID modelId) {
		return Response.ok(restApiService.getList(null, modelId)).build();
	}

	@POST
	@Path(ApiRoute.restApiReport)
	@RolesAllowed(RoleList.ADMIN)
	@Produces(MediaType.APPLICATION_JSON)
	@Consumes(MediaType.APPLICATION_JSON)
	@Operation(summary = "Make a key of a report or change it", description = "With an empty id a new key is made for the report in reportId: the server makes it itself, the one sent in the request is ignored, and it comes back in the answer. Only a report of the JSON type can have keys. canInsert, canUpdate and canDelete are required but have no meaning here and are stored as false. With an id the key stays as it is and the description and the certificate are changed. useCertificate is required: with true the key carries the certificate of the calling server, sent in certificate as PEM or Base64 and read as one X.509 certificate valid today (a private key, more than one certificate or an expired one is refused); it is kept as Base64 of its DER bytes. On a change an empty certificate keeps the one the key has. With false the certificate is dropped.", requestBody = @RequestBody(description = "The key: reportId, description, useCertificate and certificate; id only when an existing key is changed", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = RestApiDTO.class))), responses = {
			@ApiResponse(responseCode = "200", description = "The key as it is stored, together with the key itself", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = RestApiDTO.class))),
			@ApiResponse(responseCode = "400", description = "reportId, useCertificate, canInsert, canUpdate or canDelete is missing, no report or key with that identifier, the report is not of the JSON type, or the certificate is missing, is not one valid certificate, or is a private key", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getUpdateReport(@Valid RestApiDTO restApiDTO) {
		return Response.ok(restApiService.getUpdate(restApiDTO, true, false)).build();
	}

	@POST
	@Path(ApiRoute.restApiModel)
	@RolesAllowed(RoleList.ADMIN)
	@Produces(MediaType.APPLICATION_JSON)
	@Consumes(MediaType.APPLICATION_JSON)
	@Operation(summary = "Make a key of a table or change it", description = "With an empty id a new key is made for the table in modelId: the server makes it itself, the one sent in the request is ignored, and it comes back in the answer. What a call with this key may do in that table is set with canInsert (add records), canUpdate (change records) and canDelete (delete records); all three are required. With an id the key stays as it is and the description, the certificate and these three are changed. useCertificate and the certificate work the same as for the key of a report: with true the key carries the certificate of the calling server (PEM or Base64, one X.509 certificate valid today, kept as Base64 of its DER bytes), on a change an empty certificate keeps the one the key has, and with false it is dropped.", requestBody = @RequestBody(description = "The key: modelId, description, canInsert, canUpdate, canDelete, useCertificate and certificate; id only when an existing key is changed", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = RestApiDTO.class))), responses = {
			@ApiResponse(responseCode = "200", description = "The key as it is stored, together with the key itself", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = RestApiDTO.class))),
			@ApiResponse(responseCode = "400", description = "modelId, useCertificate, canInsert, canUpdate or canDelete is missing, no table or key with that identifier, the model is not a table, or the certificate is missing, is not one valid certificate, or is a private key", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getUpdateModel(@Valid RestApiDTO restApiDTO) {
		return Response.ok(restApiService.getUpdate(restApiDTO, false, true)).build();
	}

	@DELETE
	@Path(ApiRoute.restApiListId)
	@RolesAllowed(RoleList.ADMIN)
	@Operation(summary = "Take a key away", description = "Deletes the key, so the call that carries it stops working from that moment on. The report or the table itself stays as it is, and so do the records already written. The response body is empty.", responses = {
			@ApiResponse(responseCode = "204", description = "The key was taken away"),
			@ApiResponse(responseCode = "400", description = "No key with that identifier", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getDelete(
			@Parameter(description = "Identifier of the key", required = true) @PathParam("id") UUID id) {
		restApiService.getDelete(id);
		return Response.noContent().build();

	}
}
