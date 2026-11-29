package rs.formuvia.bpm.controller;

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
import rs.formuvia.bpm.service.BpmProcessExecuteService;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;

@Tag(name = "Process execution", description = "Starting a process on a record of its table and running its steps. Requires a valid session; the user needs the update role of the table the process belongs to. While a process runs on a record, the record cannot be changed or deleted, its procedures cannot be run, and the process itself cannot be changed or deleted.")
@Path("")
public class BpmProcessExecuteController {

	@Inject
	private BpmProcessExecuteService bpmProcessExecuteService;

	@Path(ApiRoute.bpmProcessExecute)
	@POST
	@Operation(summary = "Start process", description = "Starts the process on one record of its table. The start procedure of the process, if there is one, is called with the identifier of the new run. Then the first steps are entered, and every step that is not a task runs at once and leads to the next ones: a procedure step calls its procedure with the identifier of the step in this run, a notification step sends its subject and text (with #column# replaced by the values of the record) to its users or to everyone in its group, in the application and by mail. A step with an entry condition that is not met is skipped and its branch goes no further. A step after several steps is entered once at least atLeastEnter of them have passed on the branch that leads to it; the ones still open are then closed. A task stops the run there: its user, or everyone in its group, is told about it. The run ends when a step that ends the process is reached, after which the end procedure of the process, if there is one, is called.", responses = {
			@ApiResponse(responseCode = "204", description = "Process started"),
			@ApiResponse(responseCode = "400", description = "The process or the record does not exist, or the process is already running on the record", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "Current user does not have the update role of the table", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getExecuteProcess(
			@Parameter(description = "Process identifier", required = true) @PathParam("processModelId") UUID processModelId,
			@Parameter(description = "Identifier of the record of the process table", required = true) @PathParam("dataId") UUID dataId) {
		bpmProcessExecuteService.executeProcess(processModelId, dataId);
		return Response.noContent().build();
	}
}
