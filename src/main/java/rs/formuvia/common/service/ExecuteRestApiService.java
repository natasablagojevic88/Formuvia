package rs.formuvia.common.service;

import java.util.LinkedHashMap;
import java.util.UUID;

import jakarta.ws.rs.core.Response;
import rs.formuvia.common.enums.TrackAction;

public interface ExecuteRestApiService {

	Response getExecuteRestApi(UUID id, LinkedHashMap<String, Object> body, TrackAction trackAction, UUID dataId);

}
