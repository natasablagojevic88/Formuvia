package rs.formuvia.bpm.controller;

import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.bpm.dto.ShowTaskDTO;
import rs.formuvia.bpm.dto.TaskListDTO;
import rs.formuvia.bpm.dto.TaskUserResponseDTO;
import rs.formuvia.bpm.service.BpmProcessExecuteService;
import rs.formuvia.common.dto.ComboboxDTO;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;

@Tag(name = "Process execution", description = "Starting a process on a record of its table and running its steps. Requires a valid session; to start a process the user needs the update role of the table the process belongs to; a task is seen and taken by its user or its group. While a process runs on a record, the record cannot be changed or deleted, its procedures cannot be run, and the process itself cannot be changed or deleted.")
@Path("")
public class BpmProcessExecuteController {

	@Inject
	private BpmProcessExecuteService bpmProcessExecuteService;

	@Path(ApiRoute.bpmProcessListTask)
	@GET
	@Operation(summary = "My tasks", description = "Every active task of the current user: the tasks given to the user, the tasks the user has taken, and the tasks of the user's groups that nobody has taken yet. The newest come first. They all come at once, so there is no paging.", responses = {
			@ApiResponse(responseCode = "200", description = "The tasks", content = @Content(mediaType = MediaType.APPLICATION_JSON, array = @ArraySchema(schema = @Schema(implementation = TaskListDTO.class)))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getListTasks() {

		return Response.ok(bpmProcessExecuteService.getListTasks()).build();
	}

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

	@Path(ApiRoute.bpmProcessTakeTask)
	@POST
	@Operation(summary = "Take task", description = "Takes a task given to a group: from now on it belongs to the current user, who has to be in that group, and the others of the group no longer get it.", responses = {
			@ApiResponse(responseCode = "204", description = "Task taken"),
			@ApiResponse(responseCode = "400", description = "The task does not exist or is no longer active, it has already been taken, it does not belong to a group, or the current user is not in its group", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getTakeTask(
			@Parameter(description = "Identifier of the task, the step of the run", required = true) @PathParam("taskId") UUID taskId) {
		bpmProcessExecuteService.takeTask(taskId);
		return Response.noContent().build();
	}

	@Path(ApiRoute.bpmProcessReturnTask)
	@POST
	@Operation(summary = "Return task", description = "Gives a taken task back to its group, so that anyone in the group can take it again. Only the user who took it can give it back.", responses = {
			@ApiResponse(responseCode = "204", description = "Task returned"),
			@ApiResponse(responseCode = "400", description = "The task does not exist or is no longer active, nobody has taken it, another user has taken it, it does not belong to a group, or the current user is not in its group", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getReturnTask(
			@Parameter(description = "Identifier of the task, the step of the run", required = true) @PathParam("taskId") UUID taskId) {
		bpmProcessExecuteService.returnTask(taskId);
		return Response.noContent().build();
	}

	@Path(ApiRoute.bpmProcessShowTask)
	@GET
	@Operation(summary = "Show task", description = "The form of the record the task is about, whether the task has been taken, and which fields the task may change: only the change columns of the step are editable. The task is shown to the user it belongs to or, while nobody has taken it, to everyone in its group.", responses = {
			@ApiResponse(responseCode = "200", description = "The task", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ShowTaskDTO.class))),
			@ApiResponse(responseCode = "400", description = "The task or its record does not exist, or the task is no longer active", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "403", description = "The task belongs to another user, or the current user is not in its group", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getShowTask(
			@Parameter(description = "Identifier of the task, the step of the run", required = true) @PathParam("taskId") UUID taskId) {

		return Response.ok(bpmProcessExecuteService.getShowTask(taskId)).build();
	}

	@Path(ApiRoute.bpmProcessAnswerTask)
	@POST
	@Operation(summary = "Answer task", description = "The user the task belongs to answers it, all in one transaction. ACCEPT or REJECT writes the change columns of the step from data (any other value is left out), closes the task with that decision and the comment, calls the procedure after the decision, if the step has one, with the identifier of the task, and goes on along the branch of that decision; when the branch has no step after it, the process ends. FORWARD gives the task to another active user, who is told about it in the application and by mail; nothing of the record is written and the procedure is not called.", responses = {
			@ApiResponse(responseCode = "204", description = "Task answered"),
			@ApiResponse(responseCode = "400", description = "The task does not exist or is no longer active, it is not taken by the current user, FORWARD comes without a user or with one that does not exist or is switched off, a value of the record is not valid, or the procedure after the decision fails", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getAnswerTask(@Valid TaskUserResponseDTO taskUserResponseDTO,
			@Parameter(description = "Identifier of the task, the step of the run", required = true) @PathParam("taskId") UUID taskId) {
		bpmProcessExecuteService.getAnswerTask(taskUserResponseDTO, taskId);
		return Response.noContent().build();
	}

	@Path(ApiRoute.bpmProcessAllUsers)
	@GET
	@Operation(summary = "Users to forward a task to", description = "Every active user other than the current one, sorted by name, to choose whom to forward a task to: value is the identifier of the user, option the name to show.", responses = {
			@ApiResponse(responseCode = "200", description = "The users", content = @Content(mediaType = MediaType.APPLICATION_JSON, array = @ArraySchema(schema = @Schema(implementation = ComboboxDTO.class)))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getAllUsers() {

		return Response.ok(bpmProcessExecuteService.getAllUsers()).build();
	}

	@GET
	@Path(ApiRoute.bpmProcessDownloadFile)
	@Operation(summary = "Download a file of the record of a task", description = "Returns the file stored in one column of type FILE of the record the task is about, as it is: the name of the file in Content-Disposition and its own content type. It does not ask for the view role of the table, because a task can be given to a user or a group without it; the task itself has to be taken by the current user and still active. The column is looked for among the columns of the table of the process.", responses = {
			@ApiResponse(responseCode = "200", description = "The file", content = @Content(mediaType = MediaType.APPLICATION_OCTET_STREAM)),
			@ApiResponse(responseCode = "400", description = "The task does not exist, is not taken by the current user or is no longer active, the table has no such column, or no file is stored in it", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))),
			@ApiResponse(responseCode = "401", description = "No valid session", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getDownloadFile(
			@Parameter(description = "Identifier of the task, the step of the run", required = true) @PathParam("taskId") UUID taskId,
			@Parameter(description = "Code of the column of type FILE the file is stored in", required = true) @PathParam("columnName") String columnName) {

		return bpmProcessExecuteService.getDownloadFile(taskId, columnName);
	}
}
