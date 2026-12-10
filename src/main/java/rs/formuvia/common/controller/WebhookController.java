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
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.service.WebhookService;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;
import rs.formuvia.quartz.dto.WebhookDTO;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;
import rs.formuvia.utils.RoleList;

@Path("")
@Tag(name = "Webhook keys", description = "Keys with which the outside world runs one job of the schedule: the list of the keys of a job, making a key and taking one away. All endpoints here require a valid session and the admin role. The call that runs the job is in 'Webhook' and needs no session, only the key.")
public class WebhookController {

	@Inject
	private WebhookService webhookService;

	@POST
	@RolesAllowed(RoleList.ADMIN)
	@Produces(MediaType.APPLICATION_JSON)
	@Consumes(MediaType.APPLICATION_JSON)
	@Path(ApiRoute.webhookListJobs)
	@Operation(summary = "List the keys of a job", description = "Returns one page of the keys of the job with the given identifier. Request: pageIndex (zero-based), pageSize (all rows if omitted), filters (field = WebhookDTO field name, searchOperation, value in field1) and orders (fieldName, direction ASC or DESC); the filter by the job is added by the server, so a filter on jobId is not needed. Response: name (translated table title), column (columns to show), allColumns (every WebhookDTO field with its translated label), list (keys in the WebhookDTO format: bearerToken and description), total and numberOfPages. The key itself is kept as it was made and comes back whole, so it can be read again and handed over.", requestBody = @RequestBody(description = "Page, page size, filters and sort order", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = DatabaseParameter.class))), responses = {
			@ApiResponse(responseCode = "200", description = "Page of the keys of the job", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = DatabaseTable.class))),
			@ApiResponse(responseCode = "400", description = "A filter or sort names an unknown field", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getWebhookJobsTable(DatabaseParameter databaseParameter,
			@Parameter(description = "Identifier of the job whose keys are returned", required = true) @PathParam("jobId") UUID jobId) {
		return Response.ok(webhookService.getWebhookTable(databaseParameter, jobId, null)).build();
	}

	@POST
	@RolesAllowed(RoleList.ADMIN)
	@Produces(MediaType.APPLICATION_JSON)
	@Consumes(MediaType.APPLICATION_JSON)
	@Path(ApiRoute.webhookListProcesses)
	@Operation(summary = "Keys of a process", description = "Returns a page of the webhook keys of one process, with the same paging, filters and sorting as every table. Each key starts that process on the record named in the call.", responses = {
			@ApiResponse(responseCode = "200", description = "The page of keys", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = DatabaseTable.class))),
			@ApiResponse(responseCode = "400", description = "A filter or sort names an unknown field", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getWebhookProcessesTable(DatabaseParameter databaseParameter,
			@Parameter(description = "Identifier of the process whose keys are returned", required = true) @PathParam("processId") UUID processId) {
		return Response.ok(webhookService.getWebhookTable(databaseParameter, null, processId)).build();
	}

	@POST
	@RolesAllowed(RoleList.ADMIN)
	@Produces(MediaType.APPLICATION_JSON)
	@Consumes(MediaType.APPLICATION_JSON)
	@Path(ApiRoute.webhookJob)
	@Operation(summary = "Make a key or change its description", description = "With an empty id a new key is made for the job in jobId: the server makes it itself, the one sent in the request is ignored, and it comes back in the answer. With an id the key stays as it is and the description and the certificate are changed. The description is a note about who was given the key and may be empty. useCertificate is required: with true the key carries the certificate of the calling server, sent in certificate as PEM or Base64 and read as one X.509 certificate valid today (a private key, more than one certificate or an expired one is refused); it is kept as Base64 of its DER bytes. On a change an empty certificate keeps the one the key has. With false the certificate is dropped.", requestBody = @RequestBody(description = "The key: jobId, description, useCertificate and certificate; id only when an existing key is changed", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = WebhookDTO.class))), responses = {
			@ApiResponse(responseCode = "200", description = "The key as it is stored, together with the key itself", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = WebhookDTO.class))),
			@ApiResponse(responseCode = "400", description = "No job with that identifier, or the certificate is missing, is not one valid certificate, or is a private key", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getUpdateJob(@Valid WebhookDTO itemWebhookDTO) {
		return Response.ok(webhookService.getUpdate(itemWebhookDTO, true, false)).build();
	}

	@POST
	@RolesAllowed(RoleList.ADMIN)
	@Produces(MediaType.APPLICATION_JSON)
	@Consumes(MediaType.APPLICATION_JSON)
	@Path(ApiRoute.webhookProcess)
	@Operation(summary = "Make a key of a process or change it", description = "The same as for a job, but the key belongs to the process in processId and starts it on the record named in the call (/execute/webhook/processes/{id}/{dataId}). With an empty id a new key is made: the server makes it itself, the one sent in the request is ignored, and it comes back in the answer. With an id the key stays as it is and the description and the certificate are changed. useCertificate is required: with true the key carries the certificate of the calling server, sent in certificate as PEM or Base64 and read as one X.509 certificate valid today (a private key, more than one certificate or an expired one is refused); it is kept as Base64 of its DER bytes. On a change an empty certificate keeps the one the key has. With false the certificate is dropped.", requestBody = @RequestBody(description = "The key: processId, description, useCertificate and certificate; id only when an existing key is changed", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = WebhookDTO.class))), responses = {
			@ApiResponse(responseCode = "200", description = "The key as it is stored, together with the key itself", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = WebhookDTO.class))),
			@ApiResponse(responseCode = "400", description = "processId is missing or names no process, or the certificate is missing, is not one valid certificate, or is a private key", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getUpdateProcess(@Valid WebhookDTO itemWebhookDTO) {
		return Response.ok(webhookService.getUpdate(itemWebhookDTO, false, true)).build();
	}

	@DELETE
	@RolesAllowed(RoleList.ADMIN)
	@Path(ApiRoute.webhookId)
	@Operation(summary = "Take a key away", description = "Deletes the key, so the call that carries it stops running the job from that moment on. The job itself and its timetable stay as they are. The response body is empty.", responses = {
			@ApiResponse(responseCode = "204", description = "The key was taken away"),
			@ApiResponse(responseCode = "400", description = "No key with that identifier", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user does not have the admin role", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getDelete(
			@Parameter(description = "Identifier of the key that is taken away", required = true) @PathParam("id") UUID id) {
		webhookService.getDelete(id);
		return Response.noContent().build();
	}
}
