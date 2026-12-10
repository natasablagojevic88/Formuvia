package rs.formuvia.bpm.utils;

import java.net.HttpURLConnection;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import rs.formuvia.administration.entity.AppUser;
import rs.formuvia.bpm.dto.BpmItemDTO;
import rs.formuvia.bpm.dto.BpmItemPreviousDTO;
import rs.formuvia.bpm.dto.TaskUserResponseDTO;
import rs.formuvia.bpm.entity.BpmProcessExecuteItem;
import rs.formuvia.bpm.enums.BpmExecuteStatus;
import rs.formuvia.bpm.enums.BpmResponseStatus;
import rs.formuvia.bpm.service.impl.BpmProcessExecuteServiceImpl;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.common.service.impl.CommonServiceImpl;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.model.utils.ObjectRow;
import rs.formuvia.model.utils.UpdateObject;
import rs.formuvia.utils.StaticData;
import rs.formuvia.utils.StringUtils;

public class BpmAnswerTask implements ExecuteQuery<Void> {

	private final HttpServletRequest httpServletRequest;
	private final TaskUserResponseDTO taskUserResponseDTO;
	private final UUID taskId;

	private DatabaseService databaseService = new DatabaseServiceImpl();
	private CommonService commonService;

	public BpmAnswerTask(HttpServletRequest httpServletRequest, TaskUserResponseDTO taskUserResponseDTO, UUID taskId) {
		this.httpServletRequest = httpServletRequest;
		this.taskUserResponseDTO = taskUserResponseDTO;
		this.taskId = taskId;
		this.commonService = new CommonServiceImpl(this.httpServletRequest);
	}

	@Override
	public Void execute(Connection connection) throws Exception {
		BpmProcessExecuteItem bpmProcessExecuteItem = this.databaseService.findById(taskId, BpmProcessExecuteItem.class,
				connection);

		checkTask(bpmProcessExecuteItem, commonService);

		if (taskUserResponseDTO.getStatus().equals(BpmResponseStatus.FORWARD)
				&& StringUtils.isNull(taskUserResponseDTO.getForwardUserId()))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noForewardUserChoosed", null);

		ObjectRow objectRow = new ObjectRow(httpServletRequest, bpmProcessExecuteItem.getProcessExecute().getDataId(),
				bpmProcessExecuteItem.getBpmItem().getBpmModel().getModel().getId(), false);
		LinkedHashMap<String, Object> currentRow = this.databaseService.executeQuery(objectRow, connection);

		if (!taskUserResponseDTO.getStatus().equals(BpmResponseStatus.FORWARD)) {
			List<String> columnsToChange = BpmProcessExecuteServiceImpl
					.findColumnToChange(bpmProcessExecuteItem.getBpmItem().getId());

			for (String column : columnsToChange)
				currentRow.put(column, this.taskUserResponseDTO.getData().get(column));

			UpdateObject updateObject = new UpdateObject(this.httpServletRequest, currentRow,
					bpmProcessExecuteItem.getBpmItem().getBpmModel().getModel().getId(), false, true);
			currentRow = this.databaseService.executeQuery(updateObject, connection);
		}

		bpmProcessExecuteItem.setComment(taskUserResponseDTO.getComment());
		bpmProcessExecuteItem.setEndTime(LocalDateTime.now());

		List<BpmItemPreviousDTO> children = ExecuteProcess.findChilden(bpmProcessExecuteItem.getBpmItem().getId());

		switch (taskUserResponseDTO.getStatus()) {
		case ACCEPT:
			bpmProcessExecuteItem.setStatus(BpmExecuteStatus.ACCEPT);
			break;
		case FORWARD:
			bpmProcessExecuteItem.setStatus(BpmExecuteStatus.FORWARD);
			break;
		case REJECT:
			bpmProcessExecuteItem.setStatus(BpmExecuteStatus.REJECT);
			break;

		}

		bpmProcessExecuteItem = this.databaseService.save(bpmProcessExecuteItem, connection);

		if (!taskUserResponseDTO.getStatus().equals(BpmResponseStatus.FORWARD)) {
			if (StringUtils.hasText(bpmProcessExecuteItem.getBpmItem().getProcedure()))
				ExecuteProcess.executeProcedure(bpmProcessExecuteItem.getBpmItem().getProcedure(), taskId, connection);
		}

		switch (taskUserResponseDTO.getStatus()) {
		case ACCEPT:
			List<BpmItemPreviousDTO> childrenAccept = children.stream().filter(a -> a.getPreviousAccept())
					.collect(Collectors.toList());
			if (childrenAccept.isEmpty())
				ExecuteProcess.endProcess(bpmProcessExecuteItem.getProcessExecute().getId(), connection, true);
			else {
				List<BpmItemDTO> items = ExecuteProcess.findItemsFromIds(
						childrenAccept.stream().map(a -> a.getItemId()).toList(),
						bpmProcessExecuteItem.getBpmItem().getBpmModel().getId());
				ExecuteProcess.goToNextStep(items, currentRow, connection, bpmProcessExecuteItem,
						bpmProcessExecuteItem.getProcessExecute(), httpServletRequest,
						bpmProcessExecuteItem.getProcessExecute().getDataId());
			}

			break;
		case FORWARD:
			AppUser appUser = StaticData.appUsers.stream().filter(a -> a.getActive())
					.filter(a -> a.getId().equals(this.taskUserResponseDTO.getForwardUserId())).findFirst()
					.orElseThrow(() -> new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noUserFound",
							this.taskUserResponseDTO.getForwardUserId()));
			BpmProcessExecuteItem forwardTask = new BpmProcessExecuteItem();
			forwardTask.setBpmItem(bpmProcessExecuteItem.getBpmItem());
			forwardTask.setEnterTime(LocalDateTime.now());
			forwardTask.setParent(bpmProcessExecuteItem);
			forwardTask.setStatus(BpmExecuteStatus.ACTIVE);
			forwardTask.setTaskUser(appUser);
			forwardTask.setProcessExecute(bpmProcessExecuteItem.getProcessExecute());
			forwardTask = this.databaseService.save(forwardTask, connection);

			ExecuteProcess.sendTaskNotification(List.of(appUser), forwardTask.getBpmItem(), connection,
					appUser.getEmail(), forwardTask.getId());
			break;
		case REJECT:
			List<BpmItemPreviousDTO> childrenReject = children.stream().filter(a -> !a.getPreviousAccept())
					.collect(Collectors.toList());
			if (childrenReject.isEmpty())
				ExecuteProcess.endProcess(bpmProcessExecuteItem.getProcessExecute().getId(), connection, true);
			else {
				List<BpmItemDTO> items = ExecuteProcess.findItemsFromIds(
						childrenReject.stream().map(a -> a.getItemId()).toList(),
						bpmProcessExecuteItem.getBpmItem().getBpmModel().getId());
				ExecuteProcess.goToNextStep(items, currentRow, connection, bpmProcessExecuteItem,
						bpmProcessExecuteItem.getProcessExecute(), httpServletRequest,
						bpmProcessExecuteItem.getProcessExecute().getDataId());
			}
			break;

		}

		return null;
	}

	public static void checkTask(BpmProcessExecuteItem bpmProcessExecuteItem, CommonService commonService) {

		if (StringUtils.isNull(bpmProcessExecuteItem.getTaskUser()))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "taskHasNoAssigedUser", null);

		if (!bpmProcessExecuteItem.getTaskUser().getId().equals(commonService.getUser().getId()))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "taskHasNoAssigedUser", null);

		if (!bpmProcessExecuteItem.getStatus().equals(BpmExecuteStatus.ACTIVE))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "taskIsNotActive", null);
	}

}
