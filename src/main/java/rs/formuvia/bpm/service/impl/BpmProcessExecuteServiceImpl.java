package rs.formuvia.bpm.service.impl;

import java.net.HttpURLConnection;
import java.sql.Connection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jvnet.hk2.annotations.Service;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import rs.formuvia.bpm.dto.ShowTaskDTO;
import rs.formuvia.bpm.dto.TaskListDTO;
import rs.formuvia.bpm.dto.TaskUserResponseDTO;
import rs.formuvia.bpm.entity.BpmProcessExecuteItem;
import rs.formuvia.bpm.enums.BpmExecuteStatus;
import rs.formuvia.bpm.service.BpmProcessExecuteService;
import rs.formuvia.bpm.utils.BpmAnswerTask;
import rs.formuvia.bpm.utils.ExecuteProcess;
import rs.formuvia.common.dto.ComboboxDTO;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.common.service.ResourceBundleService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.ForbiddenException;
import rs.formuvia.model.dto.ModelColumnPreviewDTO;
import rs.formuvia.model.utils.CreateForm;
import rs.formuvia.model.utils.DownloadModelFile;
import rs.formuvia.utils.StaticData;
import rs.formuvia.utils.StringUtils;

@Service
public class BpmProcessExecuteServiceImpl implements BpmProcessExecuteService {

	@Inject
	private DatabaseService databaseService;

	@Context
	private HttpServletRequest httpServletRequest;

	@Inject
	private CommonService commonService;

	@Inject
	private ResourceBundleService resourceBundleService;

	private final String LIST_TASKS_FILE = "listOfTasks.sql";

	@Override
	public List<TaskListDTO> getListTasks() {
		Map<Integer, Object> parameters = createParameters(this.commonService, null);
		List<TaskListDTO> list = this.databaseService
				.executeNativeQuery(commonService.readQueryFromFile(LIST_TASKS_FILE), parameters, TaskListDTO.class);
		list.forEach(a -> {
			a.setTaskName(resourceBundleService.getText(a.getTaskName()));
			if (a.getBpmGroup() != null)
				a.setBpmGroup(resourceBundleService.getText(a.getBpmGroup()));
		});
		return list;
	}

	private Map<Integer, Object> createParameters(CommonService commonService, Integer limit) {
		return Map.of(1, commonService.getUser().getId(), 2, commonService.getUser().getId(), 3,
				limit == null ? Integer.MAX_VALUE : limit);
	}

	@Override
	public List<TaskListDTO> getListTasks(ResourceBundleService resourceBundleService, CommonService commonService,
			Integer limit, Connection connection) {
		Map<Integer, Object> parameters = createParameters(commonService, limit);
		DatabaseService databaseService = new DatabaseServiceImpl();
		List<TaskListDTO> list = databaseService.executeNativeQuery(commonService.readQueryFromFile(LIST_TASKS_FILE),
				parameters, TaskListDTO.class, connection);
		list.forEach(a -> {
			a.setTaskName(resourceBundleService.getText(a.getTaskName()));
		});
		return list;
	}

	@Override
	public void executeProcess(UUID processModelId, UUID dataId) {
		ExecuteProcess executeProcess = new ExecuteProcess(httpServletRequest, processModelId, dataId, true);
		this.databaseService.executeQuery(executeProcess);
	}

	@Override
	public void takeTask(UUID taskId) {
		BpmProcessExecuteItem bpmProcessExecuteItem = this.databaseService.findById(taskId,
				BpmProcessExecuteItem.class);

		if (StringUtils.notNull(bpmProcessExecuteItem.getTaskUser()))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "taskAlreadyTaken", null);

		if (StringUtils.isNull(bpmProcessExecuteItem.getTaskGroup()))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "taskNoHasNoGroup", null);

		if (!checkUserInGroup(bpmProcessExecuteItem.getTaskGroup().getId()))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noLoggedUserInGroup", null);

		if (!bpmProcessExecuteItem.getStatus().equals(BpmExecuteStatus.ACTIVE))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "taskIsNotActive", null);

		bpmProcessExecuteItem.setTaskUser(commonService.getUser());
		this.databaseService.save(bpmProcessExecuteItem);

	}

	@Override
	public void returnTask(UUID taskId) {
		BpmProcessExecuteItem bpmProcessExecuteItem = this.databaseService.findById(taskId,
				BpmProcessExecuteItem.class);

		if (StringUtils.isNull(bpmProcessExecuteItem.getTaskUser()))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "taskHasNoUser", null);
		else if (!bpmProcessExecuteItem.getTaskUser().getId().equals(commonService.getUser().getId()))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "wrongUserOnTask", null);

		if (StringUtils.isNull(bpmProcessExecuteItem.getTaskGroup()))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "taskNoHasNoGroup", null);

		if (!checkUserInGroup(bpmProcessExecuteItem.getTaskGroup().getId()))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noLoggedUserInGroup", null);

		if (!bpmProcessExecuteItem.getStatus().equals(BpmExecuteStatus.ACTIVE))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "taskIsNotActive", null);

		bpmProcessExecuteItem.setTaskUser(null);
		this.databaseService.save(bpmProcessExecuteItem);

	}

	private Boolean checkUserInGroup(UUID groupId) {
		return StaticData.bpmGroupUsers.stream().filter(a -> a.getUserGroupId().equals(groupId))
				.map(a -> a.getAppUserId()).collect(Collectors.toList()).contains(commonService.getUser().getId());
	}

	@Override
	public ShowTaskDTO getShowTask(UUID taskId) {
		BpmProcessExecuteItem bpmProcessExecuteItem = this.databaseService.findById(taskId,
				BpmProcessExecuteItem.class);
		ShowTaskDTO showTaskDTO = new ShowTaskDTO();
		showTaskDTO.setIsAssigned(bpmProcessExecuteItem.getTaskUser() != null);
		showTaskDTO.setTaskName(this.resourceBundleService.getText(bpmProcessExecuteItem.getBpmItem().getName()));
		showTaskDTO.setTaskGroup(bpmProcessExecuteItem.getTaskGroup() == null ? null
				: this.resourceBundleService.getText(bpmProcessExecuteItem.getTaskGroup().getName()));

		if (bpmProcessExecuteItem.getTaskUser() != null) {
			if (!commonService.getUser().getId().equals(bpmProcessExecuteItem.getTaskUser().getId()))
				throw new ForbiddenException();
		} else {
			if (bpmProcessExecuteItem.getTaskGroup() == null)
				throw new ForbiddenException();
			else if (!checkUserInGroup(bpmProcessExecuteItem.getTaskGroup().getId()))
				throw new ForbiddenException();
		}

		if (!bpmProcessExecuteItem.getStatus().equals(BpmExecuteStatus.ACTIVE))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "taskIsNotActive", null);

		CreateForm createForm = new CreateForm(httpServletRequest,
				bpmProcessExecuteItem.getProcessExecute().getModel().getModel().getId(),
				bpmProcessExecuteItem.getProcessExecute().getDataId(), null, false);
		showTaskDTO.setForm(this.databaseService.executeQuery(createForm));

		List<String> columnToChange = findColumnToChange(bpmProcessExecuteItem.getBpmItem().getId());
		for (ModelColumnPreviewDTO field : showTaskDTO.getForm().getFields()) {
			field.setEditable(false);

			if (showTaskDTO.getIsAssigned() && columnToChange.contains(field.getCode()))
				field.setEditable(true);
		}

		return showTaskDTO;
	}

	public static List<String> findColumnToChange(UUID bpmItemId) {
		return StaticData.bpmItemsChangeColumns.stream().filter(a -> a.getBpmItemId().equals(bpmItemId))
				.map(a -> a.getModelColumnCode()).collect(Collectors.toList());
	}

	@Override
	public void getAnswerTask(TaskUserResponseDTO taskUserResponseDTO, UUID taskId) {
		BpmAnswerTask bpmAnswerTask = new BpmAnswerTask(httpServletRequest, taskUserResponseDTO, taskId);
		this.databaseService.executeQuery(bpmAnswerTask);
	}

	@Override
	public List<ComboboxDTO> getAllUsers() {
		List<ComboboxDTO> list = StaticData.appUsers.stream().filter(a -> a.getActive())
				.map(a -> new ComboboxDTO(a.getId(), a.getUsername() + " - " + a.getName() + " " + a.getSurname()))
				.toList();
		return list.stream().sorted(Comparator.comparing(ComboboxDTO::getOption)).toList();
	}

	@Override
	public Response getDownloadFile(UUID taskId, String columnName) {
		BpmProcessExecuteItem processExecuteItem = this.databaseService.findById(taskId, BpmProcessExecuteItem.class);
		BpmAnswerTask.checkTask(processExecuteItem, commonService);

		DownloadModelFile downloadModelFile = new DownloadModelFile(httpServletRequest,
				processExecuteItem.getProcessExecute().getModel().getModel().getId(),
				processExecuteItem.getProcessExecute().getDataId(), columnName, false);
		return this.databaseService.executeQuery(downloadModelFile);
	}

}
