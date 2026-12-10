package rs.formuvia.common.service;

import java.util.List;
import java.util.UUID;

import rs.formuvia.common.dto.RestApiDTO;

public interface RestApiService {

	List<RestApiDTO> getList(UUID reportId, UUID modelId);

	RestApiDTO getUpdate(RestApiDTO restApiDTO, Boolean isReport, Boolean isModel);

	void getDelete(UUID id);

}
