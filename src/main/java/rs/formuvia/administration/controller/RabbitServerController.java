package rs.formuvia.administration.controller;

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
import rs.formuvia.administration.dto.RabbitServerDTO;
import rs.formuvia.administration.service.RabbitServerService;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;
import rs.formuvia.utils.RoleList;

@Path("")
@Tag(name = "RabbitMQ servers", description = "RabbitMQ servers the application connects to: the name it is known by in the application, the server and its port, the virtual host, the user it signs in as, and whether the connection is encrypted (TLS). Every endpoint asks for the admin role, and the password is never sent back - it is only written.")
public class RabbitServerController {

	@Inject
	private RabbitServerService rabbitServerService;

	@Path(ApiRoute.rabbitmqServerTable)
	@POST
	@Consumes(MediaType.APPLICATION_JSON)
	@Produces(MediaType.APPLICATION_JSON)
	@RolesAllowed(RoleList.ADMIN)
	@Operation(operationId = "getRabbitServerTable", summary = "One page of the RabbitMQ servers", description = "Returns one page of the RabbitMQ servers, in the same shape as every other table of the application: the rows, the columns with their translated names, the whole number of rows and what the table itself can do. The page, the filters and the sorting are sent in the body; without a sort the servers come by name. The password is not among the values of a row.", requestBody = @RequestBody(description = "Page, filters and sorting", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = DatabaseParameter.class))), responses = {
			@ApiResponse(responseCode = "200", description = "One page of the RabbitMQ servers", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = DatabaseTable.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "Current user is not an administrator", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getTable(DatabaseParameter databaseParameter) {
		return Response.ok(rabbitServerService.getTable(databaseParameter)).build();
	}

	@Path(ApiRoute.rabbitmqServer)
	@POST
	@Consumes(MediaType.APPLICATION_JSON)
	@Produces(MediaType.APPLICATION_JSON)
	@RolesAllowed(RoleList.ADMIN)
	@Operation(operationId = "updateRabbitServer", summary = "Add or change a RabbitMQ server", description = "Writes a RabbitMQ server: without an identifier it is added, with one the server of that identifier is changed. The name, the host, the port, the virtual host, the username and whether the connection uses TLS are required, and two servers cannot carry the same name. A new server needs a password; a change without a password keeps the one already stored. The answer is the server as it stands, without its password.", requestBody = @RequestBody(description = "The RabbitMQ server; the identifier is empty for a new one", required = true, content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = RabbitServerDTO.class))), responses = {
			@ApiResponse(responseCode = "200", description = "The RabbitMQ server as it stands after the write, without its password", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = RabbitServerDTO.class))),
			@ApiResponse(responseCode = "400", description = "A required value is missing, the name is taken, or there is no server with that identifier", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "Current user is not an administrator", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getUpdate(@Valid RabbitServerDTO rabbitServerDTO) {
		return Response.ok(rabbitServerService.getUpdate(rabbitServerDTO)).build();
	}

	@Path(ApiRoute.rabbitmqServerId)
	@GET
	@RolesAllowed(RoleList.ADMIN)
	@Produces(MediaType.APPLICATION_JSON)
	@Operation(operationId = "getRabbitServer", summary = "One RabbitMQ server", description = "Returns one RabbitMQ server by its identifier, as the form of the entry asks for it. The password is sent back empty: it leaves the application only towards the RabbitMQ server itself.", responses = {
			@ApiResponse(responseCode = "200", description = "The RabbitMQ server, without its password", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = RabbitServerDTO.class))),
			@ApiResponse(responseCode = "400", description = "No RabbitMQ server with the given identifier", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "Current user is not an administrator", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getRabbitServer(
			@Parameter(description = "Identifier of the RabbitMQ server", required = true) @PathParam("id") UUID id) {
		return Response.ok(rabbitServerService.getRabbitServer(id)).build();
	}

	@Path(ApiRoute.rabbitmqServerId)
	@DELETE
	@RolesAllowed(RoleList.ADMIN)
	@Operation(operationId = "deleteRabbitServer", summary = "Delete a RabbitMQ server", description = "Deletes the RabbitMQ server of the given identifier. Nothing is returned.", responses = {
			@ApiResponse(responseCode = "204", description = "The RabbitMQ server has been deleted"),
			@ApiResponse(responseCode = "400", description = "No RabbitMQ server with the given identifier", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "Current user is not an administrator", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getDelete(
			@Parameter(description = "Identifier of the RabbitMQ server", required = true) @PathParam("id") UUID id) {
		rabbitServerService.getDelete(id);
		return Response.noContent().build();
	}

	@Path(ApiRoute.rabbitmqServerCheckConnection)
	@GET
	@RolesAllowed(RoleList.ADMIN)
	@Operation(operationId = "checkRabbitServerConnection", summary = "Check the connection to a RabbitMQ server", description = "Checks that the connection the application holds to the RabbitMQ server of the given identifier works, by opening a channel on it and closing it again. Nothing is returned when it works.", responses = {
			@ApiResponse(responseCode = "204", description = "The connection works"),
			@ApiResponse(responseCode = "400", description = "The connection does not work", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "Current user is not an administrator", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getCheckConnection(
			@Parameter(description = "Identifier of the RabbitMQ server", required = true) @PathParam("id") UUID id) {
		rabbitServerService.getCheckConnection(id);
		return Response.noContent().build();
	}

}
