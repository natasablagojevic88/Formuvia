package rs.formuvia.bpm.service;

import java.sql.Connection;
import java.util.List;
import java.util.UUID;

import jakarta.ws.rs.core.Response;
import rs.formuvia.bpm.dto.ShowTaskDTO;
import rs.formuvia.bpm.dto.TaskListDTO;
import rs.formuvia.bpm.dto.TaskUserResponseDTO;
import rs.formuvia.common.dto.ComboboxDTO;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.common.service.ResourceBundleService;

public interface BpmProcessExecuteService {

	List<TaskListDTO> getListTasks();

	void executeProcess(UUID processModelId, UUID dataId);

	void takeTask(UUID taskId);

	void returnTask(UUID taskId);

	ShowTaskDTO getShowTask(UUID taskId);

	void getAnswerTask(TaskUserResponseDTO taskUserResponseDTO, UUID taskId);

	List<ComboboxDTO> getAllUsers();

	List<TaskListDTO> getListTasks(ResourceBundleService resourceBundleService, CommonService commonService,
			Integer limit, Connection connection);

	Response getDownloadFile(UUID taskId, String columnName);

}
