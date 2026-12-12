package rs.formuvia.common.service.impl;

import java.util.LinkedHashMap;
import java.util.UUID;

import org.jvnet.hk2.annotations.Service;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.enums.TrackAction;
import rs.formuvia.common.service.ExecuteRestApiService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.utils.ExecuteRestApi;

@Service
public class ExecuteRestApiServiceImpl implements ExecuteRestApiService {

	@Context
	private HttpServletRequest httpServletRequest;

	@Inject
	private DatabaseService databaseService;

	@Override
	public Response getExecuteRestApi(UUID id, LinkedHashMap<String, Object> body, TrackAction trackAction,
			UUID dataId) {
		ExecuteRestApi executeRestApi = new ExecuteRestApi(httpServletRequest, id, body, trackAction, dataId);
		return databaseService.executeQuery(executeRestApi);
	}

}
