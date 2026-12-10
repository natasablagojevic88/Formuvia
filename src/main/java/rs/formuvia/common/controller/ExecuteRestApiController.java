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
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.service.ExecuteRestApiService;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;

@Path("")
@Tag(name = "REST API", description = "Reading the answer of a JSON report from outside the application. It is not reached with a session: the caller proves itself with the key, in the Authorization header. The keys are made under 'REST API keys'.")
public class ExecuteRestApiController {

	@Inject
	private ExecuteRestApiService executeRestApiService;

	@POST
	@Path(ApiRoute.executeRestApi)
	@Consumes(MediaType.APPLICATION_JSON)
	@Produces(MediaType.APPLICATION_JSON)
	@Operation(summary = "Read a JSON report by its key", description = "Runs the JSON report the key belongs to and returns its answer as it is, the same as the preview of that report in the application. The identifier in the path is the identifier of the key, not of the report. The key goes in the header, as 'Authorization: Bearer <key>', and a key that carries a certificate also needs the call to come with that certificate, proved with its private key in the TLS handshake (the same check as the webhook; behind a proxy the certificate comes in the header named in webhook.cert.header). The body is a JSON object with the parameters of the report, the code of the parameter as the name and its value, written as text, as the value; parameters that are not sent are empty. The roles of the report are not checked, because no user is logged in; the key itself is the permission.", requestBody = @RequestBody(description = "Parameters of the report: the code of a parameter and its value", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(type = "object", example = "{\"date_from\": \"2026-01-01\"}"))), responses = {
			@ApiResponse(responseCode = "200", description = "The answer of the report, the JSON value the query returned", content = @Content(mediaType = MediaType.APPLICATION_JSON)),
			@ApiResponse(responseCode = "401", description = "No key with that identifier, the Authorization header is missing or is not a Bearer header, the key is not the key with that identifier, or the key carries a certificate and the call did not come with it. The answer is the same in every case", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "400", description = "A parameter has a value of the wrong type, or the report gave no row, more than one row or a value that is not JSON", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getExecuteRestApi(LinkedHashMap<String, Object> body,
			@Parameter(description = "Identifier of the key, as it stands in the address the user copied", required = true) @PathParam("id") UUID id) {
		return executeRestApiService.getExecuteRestApi(id, body);
	}
}
