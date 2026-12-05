package rs.formuvia.common.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.dto.HomeDTO;
import rs.formuvia.common.service.HomeService;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.ErrorDetail;

@Path("")
@Tag(name = "Home", description = "What the start page shows to the signed-in user, read in one call. Requires a valid session.")
public class HomeController {

	@Inject
	private HomeService homeService;

	@Path(ApiRoute.home)
	@GET
	@Produces(MediaType.APPLICATION_JSON)
	@Operation(summary = "Get the start page", description = "Returns what the start page of the signed-in user shows, in three lists of at most 5 items each; an empty list means there is nothing to show. "
			+ "tasks: the latest process tasks waiting for the user or for a group the user is in; each with id, the task the front opens (/task/{id}), taskName (translated), enterTime, when the task arrived, and isAssignedByMe, true when the user holds it and false when it waits on the group. "
			+ "jobs: the jobs of the schedule the user may see, the one whose last run ended most recently first; each with name, status of its last run (in progress, succeeded or failed) and lastEndDate, when that run ended. A job is seen by a user who has its role, or by an administrator. "
			+ "tracks: the records the user added, changed or deleted lately, newest first; each with name, the translated name of the table, action (INSERT, UPDATE or DELETE) and changeTime. id is the record and modelId its table: they are not for display, the front opens the record with them (GET /api/preview/form/{modelId}/{id}); a deleted record can no longer be opened.", responses = {
			@ApiResponse(responseCode = "200", description = "What the start page shows", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = HomeDTO.class))),
			@ApiResponse(responseCode = "401", description = "No valid session, the access token cookie is removed", content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ErrorDetail.class))) })
	public Response getHome() {
		return Response.ok(homeService.getHome()).build();
	}
}
