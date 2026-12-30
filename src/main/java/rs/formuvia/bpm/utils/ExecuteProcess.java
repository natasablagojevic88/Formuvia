package rs.formuvia.bpm.utils;

import java.net.HttpURLConnection;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.WebApplicationException;
import rs.formuvia.administration.entity.AppUser;
import rs.formuvia.bpm.dto.BpmItemDTO;
import rs.formuvia.bpm.dto.BpmItemMailReceiveDTO;
import rs.formuvia.bpm.dto.BpmItemPreviousDTO;
import rs.formuvia.bpm.dto.BpmModelDTO;
import rs.formuvia.bpm.dto.BpmProcessExecuteDTO;
import rs.formuvia.bpm.dto.BpmProcessExecuteItemDTO;
import rs.formuvia.bpm.entity.BpmGroup;
import rs.formuvia.bpm.entity.BpmItem;
import rs.formuvia.bpm.entity.BpmModel;
import rs.formuvia.bpm.entity.BpmProcessExecute;
import rs.formuvia.bpm.entity.BpmProcessExecuteItem;
import rs.formuvia.bpm.enums.BpmExecuteStatus;
import rs.formuvia.bpm.enums.BpmExecuteType;
import rs.formuvia.common.dto.ComboboxDTO;
import rs.formuvia.common.entity.Notification;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.common.service.ResourceBundleService;
import rs.formuvia.common.service.SendMailService;
import rs.formuvia.common.service.impl.CommonServiceImpl;
import rs.formuvia.common.service.impl.ResourceBundleServiceImpl;
import rs.formuvia.common.service.impl.SendMailServiceImpl;
import rs.formuvia.database.enums.Direction;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.database.utils.QueryDatabaseOrder;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.model.dto.ModelColumnDTO;
import rs.formuvia.model.dto.ModelDTO;
import rs.formuvia.model.service.impl.ModelPreviewServiceImpl;
import rs.formuvia.model.utils.ExecuteProcedure;
import rs.formuvia.model.utils.ObjectRow;
import rs.formuvia.report.service.impl.ReportPreviewServiceImpl;
import rs.formuvia.utils.RabbitConsumer;
import rs.formuvia.utils.StaticData;
import rs.formuvia.utils.StringUtils;

public class ExecuteProcess implements ExecuteQuery<Void> {
	private final HttpServletRequest httpServletRequest;
	private final UUID processModelId;
	private final UUID dataId;
	private final Boolean checkRole;
	private final static String MESSAGE_DELIMITER = "#";
	private final static String NEW_TASK_TITLE = "newTaskTitle";
	private final static String NEW_TASK_BODY = "newTaskBody";
	private final static String TASK_URL = "task/";

	private static Logger logger = LogManager.getLogger(ExecuteProcess.class);

	private static DatabaseService databaseService = new DatabaseServiceImpl();
	private CommonService commonService;
	private static SendMailService sendMailService = new SendMailServiceImpl();
	private static ResourceBundleService resourceBundleService = new ResourceBundleServiceImpl();

	public ExecuteProcess(HttpServletRequest httpServletRequest, UUID processModelId, UUID dataId, Boolean checkRole) {
		this.httpServletRequest = httpServletRequest;
		this.processModelId = processModelId;
		this.dataId = dataId;
		this.checkRole = checkRole;
		this.commonService = new CommonServiceImpl(this.httpServletRequest);
	}

	@Override
	public Void execute(Connection connection) throws Exception {
		BpmModelDTO bpmModelDTO = findBpmModelDTO(processModelId);
		ModelDTO modelDTO = ModelPreviewServiceImpl.findModel(bpmModelDTO.getModelId());

		if (checkRole)
			commonService.checkRole(modelDTO.getUpdateRoleCode());

		if (StringUtils.notNull(bpmModelDTO.getId())
				&& ExecuteProcess.processRunning(bpmModelDTO.getId(), dataId, null, connection))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "processIsRunning", bpmModelDTO.getName());

		BpmProcessExecute bpmProcessExecute = new BpmProcessExecute();
		bpmProcessExecute.setActive(true);
		bpmProcessExecute.setDataId(dataId);
		bpmProcessExecute.setExecuteTime(LocalDateTime.now());
		bpmProcessExecute.setModel(new BpmModel(this.processModelId));

		bpmProcessExecute = databaseService.save(bpmProcessExecute, connection);

		if (StringUtils.hasText(bpmModelDTO.getStartSqlProcedure())) {
			executeProcedure(bpmModelDTO.getStartSqlProcedure(), bpmProcessExecute.getId(), connection);
		}

		LinkedHashMap<String, Object> object = getObject(this.httpServletRequest, dataId, modelDTO.getId(), connection);

		List<BpmItemDTO> itemsWithoutParent = findItemsWithoutParemt(processModelId);

		goToNextStep(itemsWithoutParent, object, connection, null, bpmProcessExecute, this.httpServletRequest,
				this.dataId);

		return null;
	}

	public static Boolean processRunning(UUID processModelId, UUID dataId, UUID modelId, Connection connection) {
		DatabaseParameter databaseParameter = DatabaseParameter.singleFilter(DatabaseFilter.valueOf("active", "true"));
		if (dataId != null)
			databaseParameter.getFilters().add(DatabaseFilter.valueOf("dataId", dataId.toString()));

		if (processModelId != null)
			databaseParameter.getFilters().add(DatabaseFilter.valueOf("modelId", processModelId.toString()));

		if (modelId != null)
			databaseParameter.getFilters().add(DatabaseFilter.valueOf("modelModelId", modelId.toString()));

		if (connection == null)
			return databaseService.exists(databaseParameter, BpmProcessExecuteDTO.class);
		else
			return databaseService.exists(databaseParameter, BpmProcessExecuteDTO.class, connection);
	}

	private static LinkedHashMap<String, Object> getObject(HttpServletRequest httpServletRequest, UUID dataid,
			UUID modelId, Connection connection) {
		return databaseService.executeQuery(new ObjectRow(httpServletRequest, dataid, modelId, false), connection);
	}

	public static void endProcess(UUID procesId, Connection connection, Boolean executeProcedure) {
		BpmProcessExecute bpmProcessExecute = databaseService.findById(procesId, BpmProcessExecute.class, connection);
		bpmProcessExecute.setActive(false);
		bpmProcessExecute.setEndTime(LocalDateTime.now());

		databaseService.save(bpmProcessExecute, connection);

		List<BpmProcessExecuteItem> activeItems = databaseService.findAll(
				DatabaseParameter.valueOf(new DatabaseFilter[] {
						DatabaseFilter.valueOf("processExecute", bpmProcessExecute.getId().toString()),
						DatabaseFilter.valueOf("status", BpmExecuteStatus.ACTIVE.name()) }),
				BpmProcessExecuteItem.class, connection);

		for (BpmProcessExecuteItem activeItem : activeItems) {
			activeItem.setStatus(BpmExecuteStatus.END);
			activeItem.setEndTime(LocalDateTime.now());
			databaseService.save(activeItem, connection);
		}

		if (executeProcedure && StringUtils.hasText(bpmProcessExecute.getModel().getEndSqlProcedure())) {
			executeProcedure(bpmProcessExecute.getModel().getEndSqlProcedure(), bpmProcessExecute.getId(), connection);
		}
	}

	private BpmModelDTO findBpmModelDTO(UUID processModelId) {
		return StaticData.bpmModels.stream().filter(a -> a.getId().equals(processModelId)).findFirst().orElseThrow(
				() -> new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noBpmModelFound", processModelId));
	}

	private static List<BpmItemPreviousDTO> bpmPrevious(UUID processModelId) {
		return StaticData.bpmPrevious.stream().filter(a -> a.getItemBpmModelId().equals(processModelId))
				.collect(Collectors.toList());
	}

	private static List<BpmItemDTO> bpmItem(UUID processModelId) {
		return StaticData.bpmModelItems.stream().filter(a -> a.getBpmModelId().equals(processModelId))
				.collect(Collectors.toList());
	}

	public static List<BpmItemPreviousDTO> findChilden(UUID parentId) {
		return StaticData.bpmPrevious.stream().filter(a -> a.getParentId().equals(parentId))
				.collect(Collectors.toList());
	}

	private static List<BpmItemPreviousDTO> findParent(BpmItem child) {
		List<BpmItemPreviousDTO> previous = bpmPrevious(child.getBpmModel().getId());
		List<BpmItemPreviousDTO> previousForParent = previous.stream().filter(a -> a.getItemId().equals(child.getId()))
				.collect(Collectors.toList());
		return previousForParent;
	}

	private List<BpmItemDTO> findItemsWithoutParemt(UUID processModelId) {
		List<BpmItemPreviousDTO> previous = bpmPrevious(processModelId);

		List<BpmItemDTO> items = bpmItem(processModelId);

		return items.stream().filter(a -> !previous.stream().map(b -> b.getItemId()).toList().contains(a.getId()))
				.toList();
	}

	private static boolean alreadyEntered(UUID processExecuteId, UUID bpmItemId, Connection connection) {
		DatabaseParameter databaseParameter = DatabaseParameter.singleFilter(
				DatabaseFilter.valueOf("processExecuteId", processExecuteId.toString()),
				DatabaseFilter.valueOf("bpmItemId", bpmItemId.toString()));
		return databaseService.exists(databaseParameter, BpmProcessExecuteItemDTO.class, connection);
	}

	public static void goToNextStep(List<BpmItemDTO> bpmItemDTOs, LinkedHashMap<String, Object> object,
			Connection connection, BpmProcessExecuteItem parent, BpmProcessExecute bpmProcessExecute,
			HttpServletRequest httpServletRequest, UUID dataId) {

		List<BpmProcessExecuteItem> itemsExecute = new ArrayList<>();
		for (BpmItemDTO item : bpmItemDTOs) {
			if (alreadyEntered(bpmProcessExecute.getId(), item.getId(), connection))
				continue;
			BpmProcessExecuteItem bpmProcessExecuteItem = new BpmProcessExecuteItem();
			bpmProcessExecuteItem.setBpmItem(databaseService.findById(item.getId(), BpmItem.class, connection));
			List<BpmItemPreviousDTO> findParent = findParent(bpmProcessExecuteItem.getBpmItem());
			List<BpmItemDTO> items = findItemsFromIds(findParent.stream().map(a -> a.getParentId()).toList(),
					bpmProcessExecuteItem.getBpmItem().getBpmModel().getId());

			int count = 0;
			List<BpmProcessExecuteItemDTO> parents = new ArrayList<>();
			for (BpmItemDTO itemParent : items) {
				DatabaseParameter databaseParameter = DatabaseParameter.singleFilter(new DatabaseFilter[] {
						DatabaseFilter.valueOf("processExecuteId", bpmProcessExecute.getId().toString()),
						DatabaseFilter.valueOf("bpmItemId", itemParent.getId().toString()) });
				databaseParameter.getOrders().add(QueryDatabaseOrder.valueOf("enterTime", Direction.DESC));
				List<BpmProcessExecuteItemDTO> checkItems = databaseService.findAll(databaseParameter,
						BpmProcessExecuteItemDTO.class, connection);
				if (checkItems.isEmpty())
					continue;
				BpmItemPreviousDTO link = findParent.stream().filter(a -> a.getParentId().equals(itemParent.getId()))
						.findFirst().get();
				parents.add(checkItems.getFirst());
				BpmExecuteStatus status = checkItems.getFirst().getStatus();
				if (status.equals(BpmExecuteStatus.END)
						|| (status.equals(BpmExecuteStatus.ACCEPT) && link.getPreviousAccept())
						|| (status.equals(BpmExecuteStatus.REJECT) && !link.getPreviousAccept()))
					count++;

			}

			if (count < bpmProcessExecuteItem.getBpmItem().getAtLeastEnter() && (!items.isEmpty()))
				continue;

			for (BpmProcessExecuteItemDTO itemParent : parents) {
				BpmProcessExecuteItem executeParentItem = databaseService.findById(itemParent.getId(),
						BpmProcessExecuteItem.class, connection);
				if (!executeParentItem.getStatus().equals(BpmExecuteStatus.ACTIVE))
					continue;
				executeParentItem.setStatus(BpmExecuteStatus.END);
				executeParentItem.setEndTime(LocalDateTime.now());
				databaseService.save(executeParentItem, connection);

			}
			bpmProcessExecuteItem.setEnterTime(LocalDateTime.now());
			bpmProcessExecuteItem.setParent(parent);
			bpmProcessExecuteItem.setProcessExecute(bpmProcessExecute);
			bpmProcessExecuteItem.setStatus(BpmExecuteStatus.ACTIVE);
			bpmProcessExecuteItem
					.setTaskGroup(StringUtils.isNull(item.getBpmGroupId()) ? null : new BpmGroup(item.getBpmGroupId()));
			bpmProcessExecuteItem
					.setTaskUser(StringUtils.isNull(item.getAppUserId()) ? null : new AppUser(item.getAppUserId()));

			if (StringUtils.hasText(item.getSqlCondition()))
				if (!checkItemCondition(item.getSqlCondition(), object, connection))
					bpmProcessExecuteItem.setStatus(BpmExecuteStatus.SKIPPED);

			bpmProcessExecuteItem = databaseService.save(bpmProcessExecuteItem, connection);
			itemsExecute.add(bpmProcessExecuteItem);
		}

		DatabaseParameter activeParameter = DatabaseParameter.singleFilter(
				DatabaseFilter.valueOf("processExecuteId", bpmProcessExecute.getId().toString()),
				DatabaseFilter.valueOf("status", BpmExecuteStatus.ACTIVE.name()));

		if (!databaseService.exists(activeParameter, BpmProcessExecuteItemDTO.class, connection))
			endProcess(bpmProcessExecute.getId(), connection, true);

		for (BpmProcessExecuteItem executeItem : itemsExecute.stream()
				.filter(a -> a.getStatus().equals(BpmExecuteStatus.ACTIVE)).toList()) {

			executeItem(executeItem, connection, object, httpServletRequest, dataId);

		}
	}

	private static void executeItem(BpmProcessExecuteItem executeItem, Connection connection,
			LinkedHashMap<String, Object> object, HttpServletRequest httpServletRequest, UUID dataid) {

		BpmItem bpmItem = executeItem.getBpmItem();

		BpmProcessExecuteItem current = databaseService.findById(executeItem.getId(), BpmProcessExecuteItem.class,
				connection);
		if (!current.getStatus().equals(BpmExecuteStatus.ACTIVE) || !current.getProcessExecute().getActive())
			return;

		Savepoint savepoint;
		try {
			savepoint = connection.setSavepoint();
		} catch (SQLException e) {
			throw new WebApplicationException(e);
		}

		try {

			switch (bpmItem.getType()) {
			case EXECUTE_PROCEDURE:

				executeProcedure(bpmItem.getProcedure(), executeItem.getId(), connection);

				executeItem.setStatus(BpmExecuteStatus.END);
				executeItem.setEndTime(LocalDateTime.now());
				executeItem = databaseService.save(executeItem, connection);
				break;
			case SEND_NOTIFICATION:
				List<BpmItemMailReceiveDTO> reveice = StaticData.bpmItemMaisReceives.stream()
						.filter(a -> a.getBpmItemId().equals(bpmItem.getId())).collect(Collectors.toList());
				List<UUID> receiveIds = bpmItem.getBpmGroup() != null ? findAppUserIdForGroup(bpmItem.getBpmGroup())
						: reveice.stream().map(a -> a.getAppUserId()).toList();
				List<AppUser> usersToReceive = findUsersFromIds(receiveIds);
				String body = changeObjectData(object, bpmItem.getMailBody(),
						executeItem.getProcessExecute().getModel().getModel().getId(), true);
				String title = changeObjectData(object, bpmItem.getMailSubject(),
						executeItem.getProcessExecute().getModel().getModel().getId(), false);
				for (AppUser user : usersToReceive) {
					Notification notification = new Notification();
					notification.setAppUser(user);
					notification.setBody(body);
					notification.setTitle(title);
					notification.setNotificationDate(LocalDateTime.now());
					notification.setSeen(false);
					databaseService.save(notification, connection);
				}
				String receiveEmail = usersToReceive.stream().filter(a -> StringUtils.hasText(a.getEmail()))
						.map(a -> a.getEmail()).collect(Collectors.joining(", "));

				if (StringUtils.hasText(receiveEmail))
					sendMailService.sendMail(bpmItem.getBpmModel().getSmtp(), receiveEmail, title, body);
				executeItem.setStatus(BpmExecuteStatus.END);
				executeItem.setEndTime(LocalDateTime.now());
				executeItem = databaseService.save(executeItem, connection);
				break;
			case TASK:
				List<UUID> userIds = bpmItem.getBpmGroup() != null ? findAppUserIdForGroup(bpmItem.getBpmGroup())
						: List.of(bpmItem.getAppUser().getId());
				List<AppUser> users = findUsersFromIds(userIds);

				String receiveUsersEmail = users.stream().filter(a -> StringUtils.hasText(a.getEmail()))
						.map(a -> a.getEmail()).collect(Collectors.joining(", "));

				sendTaskNotification(users, bpmItem, connection, receiveUsersEmail, executeItem.getId());

				break;
			}
			connection.releaseSavepoint(savepoint);

		} catch (Exception e) {

			logger.error(e.getMessage(), e);
			try {
				connection.rollback(savepoint);
			} catch (SQLException e1) {
				throw new WebApplicationException(e1);
			}

			executeItem.setStatus(BpmExecuteStatus.ERROR);
			executeItem.setEndTime(LocalDateTime.now());
			executeItem.setError(RabbitConsumer.getMessageFromMapper(e));
			executeItem.setBodyError(RabbitConsumer.createMessageLines(e));
			executeItem = databaseService.save(executeItem, connection);

			endProcess(executeItem.getProcessExecute().getId(), connection, false);

			return;
		}

		if (!bpmItem.getType().equals(BpmExecuteType.TASK))
			if (bpmItem.getIsAcceptEnd() || bpmItem.getIsRejectEnd())
				endProcess(executeItem.getProcessExecute().getId(), connection, true);
			else {
				LinkedHashMap<String, Object> newObject = getObject(httpServletRequest, dataid,
						bpmItem.getBpmModel().getModel().getId(), connection);
				List<BpmItemPreviousDTO> children = findChilden(bpmItem.getId());
				List<BpmItemDTO> childrenItems = findItemsFromIds(children.stream().map(a -> a.getItemId()).toList(),
						bpmItem.getBpmModel().getId());
				goToNextStep(childrenItems, newObject, connection, executeItem, executeItem.getProcessExecute(),
						httpServletRequest, dataid);
			}
	}

	public static void sendTaskNotification(List<AppUser> users, BpmItem bpmItem, Connection connection,
			String receiveUsersEmail, UUID taskId) {

		for (AppUser user : users) {
			Notification notification = new Notification();
			notification.setAppUser(user);
			notification.setBody(resourceBundleService.getText(NEW_TASK_BODY) + ": " + bpmItem.getName());
			notification.setTitle(resourceBundleService.getText(NEW_TASK_TITLE));
			notification.setNotificationDate(LocalDateTime.now());
			notification.setSeen(false);
			notification.setUrl(TASK_URL + taskId);
			databaseService.save(notification, connection);
		}

		if (StringUtils.hasText(receiveUsersEmail))
			sendMailService.sendMail(bpmItem.getBpmModel().getSmtp(), receiveUsersEmail,
					resourceBundleService.getText(NEW_TASK_TITLE),
					resourceBundleService.getText(NEW_TASK_BODY) + ": " + bpmItem.getName());
	}

	public static void executeProcedure(String procedure, UUID parameter, Connection connection) {
		String query = ExecuteProcedure.queryProcedureQuery(procedure);
		Map<Integer, Object> parameters = Map.of(1, parameter);

		databaseService.executeUpdateQuery(query, parameters, connection);
	}

	public static List<BpmItemDTO> findItemsFromIds(List<UUID> ids, UUID bpmModelId) {
		return bpmItem(bpmModelId).stream().filter(a -> ids.contains(a.getId())).collect(Collectors.toList());
	}

	private static List<UUID> findAppUserIdForGroup(BpmGroup bpmGroup) {
		return StaticData.bpmGroupUsers.stream().filter(a -> a.getUserGroupId().equals(bpmGroup.getId()))
				.map(a -> a.getAppUserId()).collect(Collectors.toList());
	}

	private static List<AppUser> findUsersFromIds(List<UUID> userIds) {
		return StaticData.appUsers.stream().filter(a -> a.getActive()).filter(a -> userIds.contains(a.getId()))
				.collect(Collectors.toList());
	}

	private static String changeObjectData(LinkedHashMap<String, Object> object, String text, UUID modelId,
			boolean html) {

		List<ModelColumnDTO> columnsWithCodebook = StaticData.modelColumns.stream()
				.filter(a -> a.getModelId().equals(modelId)).filter(a -> a.getCodebookId() != null)
				.collect(Collectors.toList());

		Iterator<String> iterator = object.keySet().iterator();
		while (iterator.hasNext()) {
			String key = iterator.next();

			if (!text.contains(MESSAGE_DELIMITER + key + MESSAGE_DELIMITER))
				continue;
			Object value = object.get(key);
			String comboboxValue = null;
			if (columnsWithCodebook.stream().filter(a -> a.getCode().equals(key)).count() > 0 && value != null) {
				ModelColumnDTO column = columnsWithCodebook.stream().filter(a -> a.getCode().equals(key)).findFirst()
						.get();
				ComboboxDTO combobox = StaticData.modelCodebook.getOrDefault(column.getCodebookId(), List.of()).stream()
						.filter(a -> a.getValue().toString().equals(value.toString())).findFirst().orElse(null);

				if (combobox != null)
					comboboxValue = combobox.getOption();

			}
			String replacement = value == null ? "" : comboboxValue != null ? comboboxValue : value.toString();
			text = text.replace(MESSAGE_DELIMITER + key + MESSAGE_DELIMITER,
					html ? escapeHtml(replacement) : replacement);
		}

		return text;
	}

	private static String escapeHtml(String value) {
		StringBuilder escaped = new StringBuilder(value.length());
		for (char c : value.toCharArray()) {
			switch (c) {
			case '&' -> escaped.append("&amp;");
			case '<' -> escaped.append("&lt;");
			case '>' -> escaped.append("&gt;");
			case '"' -> escaped.append("&quot;");
			case '\'' -> escaped.append("&#39;");
			case '\n' -> escaped.append("<br>");
			case '\r' -> {
			}
			default -> escaped.append(c);
			}
		}
		return escaped.toString();
	}

	@SuppressWarnings("unchecked")
	private static Boolean checkItemCondition(String query, LinkedHashMap<String, Object> objects,
			Connection connection) {
		Object[] queryPart = ReportPreviewServiceImpl.getQueryPart(query);
		String queryForBase = queryPart[0].toString();
		List<String> parameterList = (List<String>) queryPart[1];

		Map<Integer, Object> parameters = new HashMap<>();

		int index = 0;
		for (String parameter : parameterList) {
			index++;
			parameters.put(index, objects.get(parameter));
		}
		List<Boolean> checkQuery = databaseService.executeNativeQuery(queryForBase, parameters, Boolean.class,
				connection);

		if (checkQuery.isEmpty())
			return false;

		return Boolean.TRUE.equals(checkQuery.getFirst());

	}

}
