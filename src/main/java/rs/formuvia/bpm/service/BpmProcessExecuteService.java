package rs.formuvia.bpm.service;

import java.util.List;
import java.util.UUID;

import rs.formuvia.bpm.dto.ShowTaskDTO;
import rs.formuvia.bpm.dto.TaskListDTO;
import rs.formuvia.bpm.dto.TaskUserResponseDTO;

public interface BpmProcessExecuteService {

	List<TaskListDTO> getListTasks();

	void executeProcess(UUID processModelId, UUID dataId);

	void takeTask(UUID taskId);

	void returnTask(UUID taskId);

	ShowTaskDTO getShowTask(UUID taskId);

	void getAnswerTask(TaskUserResponseDTO taskUserResponseDTO, UUID taskId);

}
