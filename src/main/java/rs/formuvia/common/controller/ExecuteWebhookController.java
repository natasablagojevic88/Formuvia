package rs.formuvia.common.controller;

import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.inject.Inject;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.service.ExecuteWebhookService;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;

@Path("")
@Tag(name = "Webhook", description = "Running a job of the schedule from outside the application. This is the only endpoint that is not reached with a session: the caller proves itself with the key of the webhook, in the Authorization header. The keys are made under 'Webhook keys'.")
public class ExecuteWebhookController {

	@Inject
	private ExecuteWebhookService executeWebhookService;

	@Path(ApiRoute.webhookExecute)
	@POST
	@Operation(summary = "Run a job by its webhook key", description = "Runs the job the key belongs to, right away, and does the same thing the schedule does: the report is made and sent, written into a file, or only run. The identifier in the path is the identifier of the key, not of the job, so every key has an address of its own and a key that is taken away stops working. The request carries no body; the key goes in the header, as 'Authorization: Bearer <key>'. A key that carries a certificate also needs the call to come with that certificate, proved with its private key in the TLS handshake (curl --cert ... --key ..., over https). Behind a proxy the certificate reaches the server in the header named in webhook.cert.header, so the proxy must throw away that header when the caller sends it. The answer comes back when the job is done, and nothing is returned. No session and no cookie are needed.", responses = {
			@ApiResponse(responseCode = "204", description = "The job went through"),
			@ApiResponse(responseCode = "401", description = "No webhook with that identifier, the Authorization header is missing or is not a Bearer header, the key is not the key of this webhook, or the key carries a certificate and the call did not come with it. The answer is the same in every case, so it does not tell which one it was; the session of a logged-in user is left as it is", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "400", description = "The job did not go through", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getExecuteWebhook(
			@Parameter(description = "Identifier of the webhook key, as it stands in the address the user copied", required = true) @PathParam("id") UUID id) {
		executeWebhookService.getExecute(id, null);
		return Response.noContent().build();
	}

	@Path(ApiRoute.webhookExecuteProcesses)
	@POST
	@Operation(summary = "Start a process on a record by its webhook key", description = "Starts the process the key belongs to on one record of the table of that process, the same as starting it from the row in the application, but without a session: the key goes in the header, as 'Authorization: Bearer <key>', and a key that carries a certificate also needs the call to come with that certificate (see the call of a job). The record is named by its identifier in the path. The roles of the table are not checked, because no user is logged in; the key itself is the permission. Steps, mails and notifications follow as they do for a process started in the application. The request carries no body, and nothing is returned. A key of a job called on this address runs its job, and the identifier of the record is not used.", responses = {
			@ApiResponse(responseCode = "204", description = "The process was started"),
			@ApiResponse(responseCode = "401", description = "No webhook with that identifier, the Authorization header is missing or is not a Bearer header, the key is not the key of this webhook, or the key carries a certificate and the call did not come with it. The answer is the same in every case", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "400", description = "No record with that identifier in the table of the process, the process is already running on that record, or a step of the process refused to go on", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getExecuteWebhookProcesses(
			@Parameter(description = "Identifier of the webhook key, as it stands in the address the user copied", required = true) @PathParam("id") UUID id,
			@Parameter(description = "Identifier of the record of the table the process is started on", required = true) @PathParam("dataId") UUID dataId) {
		executeWebhookService.getExecute(id, dataId);
		return Response.noContent().build();
	}
}
