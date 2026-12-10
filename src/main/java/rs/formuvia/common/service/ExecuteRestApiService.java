package rs.formuvia.common.service;

import java.util.LinkedHashMap;
import java.util.UUID;

import jakarta.ws.rs.core.Response;

public interface ExecuteRestApiService {

	Response getExecuteRestApi(UUID id, LinkedHashMap<String, Object> body);

}
