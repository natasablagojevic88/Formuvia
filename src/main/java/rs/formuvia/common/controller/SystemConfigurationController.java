package rs.formuvia.common.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.dto.SystemConfigurationDTO;
import rs.formuvia.common.service.SystemConfigurationService;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;
import rs.formuvia.utils.RoleList;

@Path("")
@Tag(name = "System settings", description = "Settings that hold for the whole application, kept as one record: whether signing in asks for a code sent by mail, the mail server it goes through and the mail itself.")
public class SystemConfigurationController {

	@Inject
	private SystemConfigurationService systemConfigurationService;

	@Path(ApiRoute.systemConfiguration)
	@GET
	@RolesAllowed(RoleList.ADMIN)
	@Operation(summary = "Read the system settings", description = "Returns the settings. While none have been saved, the id is empty and the sign-in code is off.", responses = {
			@ApiResponse(responseCode = "200", description = "The settings", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = SystemConfigurationDTO.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user is not an administrator", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getSystemConfiguration() {
		return Response.ok(systemConfigurationService.getSystemConfiguration()).build();
	}

	@Path(ApiRoute.systemConfiguration)
	@POST
	@RolesAllowed(RoleList.ADMIN)
	@Operation(summary = "Save the system settings", description = "Saves the settings and returns them. When useMfa is true, the mail server, the subject and the text of the mail and the number of attempts are required and the text has to contain #CODE#, which is replaced with the code of every login. When it is false, those are cleared.", requestBody = @RequestBody(description = "The settings, with the id they were read with", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = SystemConfigurationDTO.class))), responses = {
			@ApiResponse(responseCode = "200", description = "The saved settings", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = SystemConfigurationDTO.class))),
			@ApiResponse(responseCode = "400", description = "A required value is missing, or the text of the mail has no #CODE#", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The user is not an administrator", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getSystemConfigurationUpdate(@Valid SystemConfigurationDTO systemConfigurationDTO) {
		return Response.ok(systemConfigurationService.getSystemConfigurationUpdate(systemConfigurationDTO)).build();
	}
}
