package rs.formuvia.bpm.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.Savepoint;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.servlet.http.HttpServletRequest;
import rs.formuvia.administration.entity.AppUser;
import rs.formuvia.administration.entity.Smtp;
import rs.formuvia.bpm.dto.BpmItemChangeColumnDTO;
import rs.formuvia.bpm.dto.BpmItemDTO;
import rs.formuvia.bpm.dto.BpmItemMailReceiveDTO;
import rs.formuvia.bpm.dto.BpmItemPreviousDTO;
import rs.formuvia.bpm.dto.BpmModelDTO;
import rs.formuvia.bpm.dto.BpmProcessExecuteDTO;
import rs.formuvia.bpm.dto.BpmProcessExecuteItemDTO;
import rs.formuvia.bpm.dto.TaskUserResponseDTO;
import rs.formuvia.bpm.entity.BpmItem;
import rs.formuvia.bpm.entity.BpmModel;
import rs.formuvia.bpm.entity.BpmProcessExecute;
import rs.formuvia.bpm.entity.BpmProcessExecuteItem;
import rs.formuvia.bpm.enums.BpmExecuteStatus;
import rs.formuvia.bpm.enums.BpmExecuteType;
import rs.formuvia.bpm.enums.BpmResponseStatus;
import rs.formuvia.common.entity.Notification;
import rs.formuvia.common.service.SendMailService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.NoDataFoundException;
import rs.formuvia.model.dto.ModelDTO;
import rs.formuvia.model.entity.Model;
import rs.formuvia.model.utils.ObjectRow;
import rs.formuvia.model.utils.UpdateObject;
import rs.formuvia.utils.StaticData;

/**
 * One run of a process from start to end, as ExecuteProcess and BpmAnswerTask
 * drive it: the start, a task for a person, accept, reject and forward, steps
 * that only call a procedure, a step that waits for two branches, an end, and a
 * step that fails. The design is put into StaticData the way LoadStaticData
 * fills it. The database lives in memory and, like the real one, reads a row
 * together with the rows it points to (ExecuteNativeQueryImpl asks findById for
 * every relation); a procedure is only written down, a mail is only kept, and
 * the record of the table is a map. How an entry condition is read is tested in
 * ExecuteProcessConditionTest; here a condition only answers no, for what a
 * skipped step does to the run.
 */
class ProcessRunTest {

	private static final String DEFAULT_LANGUAGE = "default.language";

	private final UUID modelId = UUID.randomUUID();
	private final UUID processId = UUID.randomUUID();
	private final UUID dataId = UUID.randomUUID();

	private final Map<Class<?>, List<Object>> stored = new LinkedHashMap<>();
	private final List<String> procedures = new ArrayList<>();
	private final List<String[]> mails = new ArrayList<>();
	private final List<LinkedHashMap<String, Object>> updates = new ArrayList<>();
	private final List<String> rollbacks = new ArrayList<>();
	private String failingProcedure;

	private final LinkedHashMap<String, Object> record = new LinkedHashMap<>();
	private final AppUser ana = user("ana", "ana@example.com", true);
	private final AppUser marko = user("marko", "marko@example.com", true);
	private final AppUser petar = user("petar", "petar@example.com", false);
	private BpmModel process;

	private final Map<String, Object> before = new LinkedHashMap<>();
	private Object languageBefore;

	// ---------------------------------------------------------------- the memory

	private void store(Object row) {
		List<Object> rows = stored.computeIfAbsent(row.getClass(), _ -> new ArrayList<>());
		if (rows.stream().noneMatch(a -> a == row))
			rows.add(row);
	}

	@SuppressWarnings("unchecked")
	private <C> List<C> rows(Class<C> type) {
		return (List<C>) stored.getOrDefault(type, List.of());
	}

	private Object byId(Class<?> type, Object id) {
		if (type == AppUser.class)
			return StaticData.appUsers.stream().filter(a -> a.getId().equals(id)).findFirst().orElse(null);
		return stored.getOrDefault(type, List.of()).stream().filter(a -> Objects.equals(id(a), id)).findFirst()
				.orElse(null);
	}

	/** What the ORM does when it reads a row: every relation comes back whole. */
	private Object load(Object row) {
		for (Field field : row.getClass().getDeclaredFields()) {
			field.setAccessible(true);
			try {
				Object value = field.get(row);
				if (value == null || field.getName().equals("id") || !hasId(value.getClass()))
					continue;
				Object whole = byId(value.getClass(), id(value));
				if (whole != null && whole != value)
					field.set(row, whole);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
		return row;
	}

	private static boolean hasId(Class<?> type) {
		try {
			type.getDeclaredField("id");
			return type.getPackageName().startsWith("rs.formuvia") && type.getPackageName().contains(".entity");
		} catch (NoSuchFieldException e) {
			return false;
		}
	}

	private static Object id(Object row) {
		try {
			Field field = row.getClass().getDeclaredField("id");
			field.setAccessible(true);
			return field.get(row);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void setId(Object row) {
		try {
			Field field = row.getClass().getDeclaredField("id");
			field.setAccessible(true);
			if (field.get(row) == null)
				field.set(row, UUID.randomUUID());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static String filter(DatabaseParameter parameter, String field) {
		return parameter.getFilters().stream().filter(a -> a.getField().equals(field)).map(DatabaseFilter::getField1)
				.findFirst().orElse(null);
	}

	private static boolean same(String filter, Object value) {
		return filter == null || filter.equals(String.valueOf(value));
	}

	private List<BpmProcessExecuteItem> steps(DatabaseParameter parameter, String run, String step) {
		List<BpmProcessExecuteItem> items = rows(BpmProcessExecuteItem.class);
		return items.stream().filter(a -> same(filter(parameter, run), a.getProcessExecute().getId()))
				.filter(a -> same(filter(parameter, step), a.getBpmItem().getId()))
				.filter(a -> same(filter(parameter, "status"), a.getStatus())).toList();
	}

	private static BpmProcessExecuteItemDTO dto(BpmProcessExecuteItem item) {
		BpmProcessExecuteItemDTO dto = new BpmProcessExecuteItemDTO();
		dto.setId(item.getId());
		dto.setProcessExecuteId(item.getProcessExecute().getId());
		dto.setBpmItemId(item.getBpmItem().getId());
		dto.setStatus(item.getStatus());
		dto.setEnterTime(item.getEnterTime());
		return dto;
	}

	private final DatabaseService database = (DatabaseService) Proxy.newProxyInstance(
			DatabaseService.class.getClassLoader(), new Class<?>[] { DatabaseService.class },
			(_, method, args) -> switch (method.getName()) {
			case "save" -> {
				setId(args[0]);
				store(load(args[0]));
				yield args[0];
			}
			case "findById" -> {
				Object row = byId((Class<?>) args[1], args[0]);
				if (row == null)
					throw new NoDataFoundException((UUID) args[0], (Class<?>) args[1]);
				yield load(row);
			}
			case "exists" -> {
				DatabaseParameter parameter = (DatabaseParameter) args[0];
				if (args[1] == BpmProcessExecuteDTO.class)
					yield rows(BpmProcessExecute.class).stream().filter(a -> same(filter(parameter, "active"), a.getActive()))
							.filter(a -> same(filter(parameter, "dataId"), a.getDataId()))
							.filter(a -> same(filter(parameter, "modelId"), a.getModel().getId())).findAny().isPresent();
				if (args[1] == BpmProcessExecuteItemDTO.class)
					yield !steps(parameter, "processExecuteId", "bpmItemId").isEmpty();
				throw new UnsupportedOperationException("exists " + args[1]);
			}
			case "findAll" -> {
				DatabaseParameter parameter = (DatabaseParameter) args[0];
				if (args[1] == BpmProcessExecuteItemDTO.class) {
					// newest first, as the order by enterTime desc asks; a later row wins a tie
					List<BpmProcessExecuteItem> found = new ArrayList<>(
							steps(parameter, "processExecuteId", "bpmItemId"));
					Collections.reverse(found);
					found.sort(Comparator.comparing(BpmProcessExecuteItem::getEnterTime).reversed());
					yield found.stream().map(ProcessRunTest::dto).toList();
				}
				if (args[1] == BpmProcessExecuteItem.class)
					yield steps(parameter, "processExecute", "bpmItem");
				throw new UnsupportedOperationException("findAll " + args[1]);
			}
			case "executeQuery" -> switch (args[0]) {
			case ObjectRow _ -> new LinkedHashMap<>(record);
			case UpdateObject update -> {
				@SuppressWarnings("unchecked")
				LinkedHashMap<String, Object> object = (LinkedHashMap<String, Object>) field(update, "object");
				updates.add(new LinkedHashMap<>(object));
				record.putAll(object);
				yield new LinkedHashMap<>(record);
			}
			default -> throw new UnsupportedOperationException("executeQuery " + args[0].getClass());
			};
			case "executeUpdateQuery" -> {
				String query = (String) args[0];
				@SuppressWarnings("unchecked")
				Map<Integer, Object> parameters = (Map<Integer, Object>) args[1];
				procedures.add(query + " " + parameters.get(1));
				if (failingProcedure != null && query.contains(failingProcedure))
					throw new CommonException(400, "theProcedureFailed", null);
				yield null;
			}
			// the only native query of a run is an entry condition, and here it always says no
			case "executeNativeQuery" -> List.of(false);
			default -> throw new UnsupportedOperationException(method.getName());
			});

	private final SendMailService mail = (SendMailService) Proxy.newProxyInstance(
			SendMailService.class.getClassLoader(), new Class<?>[] { SendMailService.class },
			(_, method, args) -> {
				if (!method.getName().equals("sendMail"))
					throw new UnsupportedOperationException(method.getName());
				mails.add(new String[] { ((Smtp) args[0]).getName(), (String) args[1], (String) args[2] });
				return null;
			});

	private final Connection connection = (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
			new Class<?>[] { Connection.class }, (_, method, _) -> switch (method.getName()) {
			case "setSavepoint" -> Proxy.newProxyInstance(Savepoint.class.getClassLoader(),
					new Class<?>[] { Savepoint.class }, (_, _, _) -> null);
			case "rollback" -> {
				rollbacks.add("rollback");
				yield null;
			}
			case "releaseSavepoint" -> null;
			default -> throw new UnsupportedOperationException(method.getName());
			});

	private static HttpServletRequest request(AppUser user) {
		return (HttpServletRequest) Proxy.newProxyInstance(HttpServletRequest.class.getClassLoader(),
				new Class<?>[] { HttpServletRequest.class },
				(_, method, args) -> method.getName().equals("getAttribute") && "AppUser".equals(args[0]) ? user
						: null);
	}

	private static Object field(Object owner, String name) {
		try {
			Field field = owner.getClass().getDeclaredField(name);
			field.setAccessible(true);
			return field.get(owner);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void setStatic(String name, Object value) throws Exception {
		Field field = ExecuteProcess.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(null, value);
	}

	private static Object getStatic(String name) throws Exception {
		Field field = ExecuteProcess.class.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(null);
	}

	// ----------------------------------------------------------------- the design

	@BeforeEach
	void design() throws Exception {
		before.put("databaseService", getStatic("databaseService"));
		before.put("sendMailService", getStatic("sendMailService"));
		before.put("appUsers", StaticData.appUsers);
		before.put("models", StaticData.models);
		before.put("bpmModels", StaticData.bpmModels);
		before.put("bpmModelItems", StaticData.bpmModelItems);
		before.put("bpmPrevious", StaticData.bpmPrevious);
		before.put("bpmItemMaisReceives", StaticData.bpmItemMaisReceives);
		before.put("bpmGroupUsers", StaticData.bpmGroupUsers);
		before.put("bpmItemsChangeColumns", StaticData.bpmItemsChangeColumns);
		languageBefore = StaticData.appProperties.get(DEFAULT_LANGUAGE);

		setStatic("databaseService", database);
		setStatic("sendMailService", mail);
		StaticData.appProperties.put(DEFAULT_LANGUAGE, "en-US");
		StaticData.appUsers = new ArrayList<>(List.of(ana, marko, petar));
		StaticData.bpmModels = new ArrayList<>();
		StaticData.bpmModelItems = new ArrayList<>();
		StaticData.bpmPrevious = new ArrayList<>();
		StaticData.bpmItemMaisReceives = new ArrayList<>();
		StaticData.bpmGroupUsers = new ArrayList<>();
		StaticData.bpmItemsChangeColumns = new ArrayList<>();

		ModelDTO modelDTO = new ModelDTO();
		modelDTO.setId(modelId);
		StaticData.models = new ArrayList<>(List.of(modelDTO));

		Model model = new Model();
		model.setId(modelId);
		model.setCode("invoice");
		store(model);
		Smtp smtp = new Smtp();
		smtp.setId(UUID.randomUUID());
		smtp.setName("Office mail");
		store(smtp);
		process = new BpmModel();
		process.setId(processId);
		process.setName("Approval of an invoice");
		process.setModel(model);
		process.setSmtp(smtp);
		process.setStartSqlProcedure("invoice_started");
		process.setEndSqlProcedure("invoice_closed");
		store(process);
		BpmModelDTO processDTO = new BpmModelDTO();
		processDTO.setId(processId);
		processDTO.setModelId(modelId);
		processDTO.setName(process.getName());
		processDTO.setStartSqlProcedure(process.getStartSqlProcedure());
		processDTO.setEndSqlProcedure(process.getEndSqlProcedure());
		StaticData.bpmModels.add(processDTO);

		record.put("id", dataId.toString());
		record.put("number", "2026-001");
		record.put("approved", null);
	}

	@AfterEach
	void restore() throws Exception {
		setStatic("databaseService", before.get("databaseService"));
		setStatic("sendMailService", before.get("sendMailService"));
		restoreList("appUsers");
		restoreList("models");
		restoreList("bpmModels");
		restoreList("bpmModelItems");
		restoreList("bpmPrevious");
		restoreList("bpmItemMaisReceives");
		restoreList("bpmGroupUsers");
		restoreList("bpmItemsChangeColumns");
		if (languageBefore == null)
			StaticData.appProperties.remove(DEFAULT_LANGUAGE);
		else
			StaticData.appProperties.put(DEFAULT_LANGUAGE, languageBefore);
	}

	private void restoreList(String name) throws Exception {
		Field field = StaticData.class.getDeclaredField(name);
		field.set(null, before.get(name));
	}

	private static AppUser user(String username, String email, boolean active) {
		AppUser user = new AppUser();
		user.setId(UUID.randomUUID());
		user.setUsername(username);
		user.setName(username);
		user.setEmail(email);
		user.setActive(active);
		return user;
	}

	private BpmItem step(String name, BpmExecuteType type, AppUser user, String procedure, boolean end) {
		BpmItem item = new BpmItem();
		item.setId(UUID.randomUUID());
		item.setBpmModel(process);
		item.setName(name);
		item.setType(type);
		item.setAppUser(user);
		item.setProcedure(procedure);
		item.setIsAcceptEnd(end);
		item.setIsRejectEnd(false);
		item.setAtLeastEnter(1);
		store(item);

		BpmItemDTO dto = new BpmItemDTO();
		dto.setId(item.getId());
		dto.setBpmModelId(processId);
		dto.setName(name);
		dto.setType(type);
		dto.setAppUserId(user == null ? null : user.getId());
		dto.setProcedure(procedure);
		dto.setIsAcceptEnd(end);
		dto.setIsRejectEnd(false);
		dto.setAtLeastEnter(1);
		StaticData.bpmModelItems.add(dto);
		return item;
	}

	private BpmItem task(String name, AppUser user) {
		return step(name, BpmExecuteType.TASK, user, null, false);
	}

	private BpmItem procedure(String name, String procedure, boolean end) {
		return step(name, BpmExecuteType.EXECUTE_PROCEDURE, null, procedure, end);
	}

	private void atLeast(BpmItem item, int count) {
		item.setAtLeastEnter(count);
		StaticData.bpmModelItems.stream().filter(a -> a.getId().equals(item.getId()))
				.forEach(a -> a.setAtLeastEnter(count));
	}

	private void skipped(BpmItem item) {
		StaticData.bpmModelItems.stream().filter(a -> a.getId().equals(item.getId()))
				.forEach(a -> a.setSqlCondition("select false"));
	}

	private void link(BpmItem parent, BpmItem child, boolean accept) {
		BpmItemPreviousDTO link = new BpmItemPreviousDTO();
		link.setId(UUID.randomUUID());
		link.setParentId(parent.getId());
		link.setItemId(child.getId());
		link.setItemBpmModelId(processId);
		link.setPreviousAccept(accept);
		StaticData.bpmPrevious.add(link);
	}

	// -------------------------------------------------------------- driving a run

	private void start() throws Exception {
		new ExecuteProcess(request(ana), processId, dataId, false).execute(connection);
	}

	private void answer(BpmProcessExecuteItem task, AppUser who, BpmResponseStatus status, AppUser forwardTo,
			Map<String, Object> data) throws Exception {
		TaskUserResponseDTO response = new TaskUserResponseDTO();
		response.setStatus(status);
		response.setForwardUserId(forwardTo == null ? null : forwardTo.getId());
		response.setComment("checked");
		if (data != null)
			response.getData().putAll(data);
		BpmAnswerTask answer = new BpmAnswerTask(request(who), response, task.getId());
		Field field = BpmAnswerTask.class.getDeclaredField("databaseService");
		field.setAccessible(true);
		field.set(answer, database);
		answer.execute(connection);
	}

	private BpmProcessExecute run() {
		List<BpmProcessExecute> runs = rows(BpmProcessExecute.class);
		assertEquals(1, runs.size());
		return runs.getFirst();
	}

	private List<BpmProcessExecuteItem> entered(BpmItem step) {
		return rows(BpmProcessExecuteItem.class).stream().filter(a -> a.getBpmItem().getId().equals(step.getId()))
				.toList();
	}

	private BpmProcessExecuteItem only(BpmItem step) {
		List<BpmProcessExecuteItem> items = entered(step);
		assertEquals(1, items.size(), step.getName() + " is entered once");
		return items.getFirst();
	}

	private List<Notification> notificationsOf(AppUser user) {
		return rows(Notification.class).stream().filter(a -> a.getAppUser().getId().equals(user.getId())).toList();
	}

	// ---------------------------------------------------------------------- tests

	@Test
	void theStartMakesARunCallsTheStartProcedureAndGivesTheFirstTaskToItsPerson() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		start();

		BpmProcessExecute run = run();
		assertTrue(run.getActive());
		assertEquals(dataId, run.getDataId());
		assertNotNull(run.getExecuteTime());
		assertEquals("call invoice_started(?) " + run.getId(), procedures.getFirst(),
				"the start procedure gets the id of the run");

		BpmProcessExecuteItem task = only(approve);
		assertEquals(BpmExecuteStatus.ACTIVE, task.getStatus());
		assertEquals(ana.getId(), task.getTaskUser().getId());
		assertNull(task.getParent(), "the first step has no step before it");

		Notification notification = notificationsOf(ana).getFirst();
		assertEquals("task/" + task.getId(), notification.getUrl(), "the notification opens the task");
		assertFalse(notification.getSeen());
		assertTrue(notification.getBody().endsWith(": Approve the invoice"));
		assertEquals(1, mails.size());
		assertEquals("Office mail", mails.getFirst()[0], "the mail goes through the server of the process");
		assertEquals("ana@example.com", mails.getFirst()[1]);
	}

	@Test
	void aProcessThatRunsOnTheRecordCannotBeStartedAgain() throws Exception {
		task("Approve the invoice", ana);
		start();
		CommonException exception = assertThrows(CommonException.class, this::start);
		assertEquals("processIsRunning", exception.getInMessage());
		assertEquals(1, rows(BpmProcessExecute.class).size());
	}

	@Test
	void aProcessWithoutStepsEndsAtOnce() throws Exception {
		start();
		BpmProcessExecute run = run();
		assertFalse(run.getActive());
		assertNotNull(run.getEndTime());
		assertEquals(List.of("call invoice_started(?) " + run.getId(), "call invoice_closed(?) " + run.getId()),
				procedures);
	}

	@Test
	void aProcedureStepThatEndsTheProcessClosesTheRun() throws Exception {
		BpmItem book = procedure("Book the invoice", "invoice_book", true);
		start();

		BpmProcessExecuteItem step = only(book);
		assertEquals(BpmExecuteStatus.END, step.getStatus());
		assertNotNull(step.getEndTime());
		assertTrue(procedures.contains("call invoice_book(?) " + step.getId()), "a step procedure gets the id of the step");
		BpmProcessExecute run = run();
		assertFalse(run.getActive());
		assertEquals("call invoice_closed(?) " + run.getId(), procedures.getLast());
	}

	@Test
	void acceptGoesOnTheAcceptBranchOnly() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		BpmItem pay = task("Pay the invoice", marko);
		BpmItem complain = task("Complain to the partner", marko);
		link(approve, pay, true);
		link(approve, complain, false);
		start();

		answer(only(approve), ana, BpmResponseStatus.ACCEPT, null, null);

		BpmProcessExecuteItem approved = only(approve);
		assertEquals(BpmExecuteStatus.ACCEPT, approved.getStatus());
		assertEquals("checked", approved.getComment());
		assertNotNull(approved.getEndTime());
		BpmProcessExecuteItem payment = only(pay);
		assertEquals(BpmExecuteStatus.ACTIVE, payment.getStatus());
		assertEquals(approved.getId(), payment.getParent().getId(), "the next step remembers where it came from");
		assertTrue(entered(complain).isEmpty());
		assertTrue(run().getActive());
		assertEquals(1, notificationsOf(marko).size());
	}

	@Test
	void rejectGoesOnTheRejectBranchOnly() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		BpmItem pay = task("Pay the invoice", marko);
		BpmItem complain = task("Complain to the partner", marko);
		link(approve, pay, true);
		link(approve, complain, false);
		start();

		answer(only(approve), ana, BpmResponseStatus.REJECT, null, null);

		assertEquals(BpmExecuteStatus.REJECT, only(approve).getStatus());
		assertEquals(BpmExecuteStatus.ACTIVE, only(complain).getStatus());
		assertTrue(entered(pay).isEmpty());
	}

	@Test
	void anAnswerWithNoStepAfterItEndsTheProcess() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		BpmItem complain = task("Complain to the partner", marko);
		link(approve, complain, false);
		start();

		answer(only(approve), ana, BpmResponseStatus.ACCEPT, null, null);

		assertTrue(entered(complain).isEmpty());
		BpmProcessExecute run = run();
		assertFalse(run.getActive());
		assertEquals("call invoice_closed(?) " + run.getId(), procedures.getLast());
	}

	@Test
	void aTaskChangesOnlyTheColumnsItsStepMayChange() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		BpmItemChangeColumnDTO column = new BpmItemChangeColumnDTO();
		column.setBpmItemId(approve.getId());
		column.setModelColumnCode("approved");
		StaticData.bpmItemsChangeColumns.add(column);
		start();

		answer(only(approve), ana, BpmResponseStatus.ACCEPT, null,
				Map.of("approved", "true", "number", "9999-999"));

		assertEquals(1, updates.size());
		assertEquals("true", updates.getFirst().get("approved"));
		assertEquals("2026-001", updates.getFirst().get("number"), "a column the step may not change stays");
	}

	@Test
	void theProcedureOfATaskRunsWithTheIdOfTheTaskAfterTheAnswer() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		approve.setProcedure("invoice_approved");
		start();
		BpmProcessExecuteItem task = only(approve);

		answer(task, ana, BpmResponseStatus.ACCEPT, null, null);
		assertTrue(procedures.contains("call invoice_approved(?) " + task.getId()));
	}

	@Test
	void forwardGivesTheSameStepToAnotherPersonAndChangesNothing() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		approve.setProcedure("invoice_approved");
		start();
		BpmProcessExecuteItem first = only(approve);

		answer(first, ana, BpmResponseStatus.FORWARD, marko, Map.of("approved", "true"));

		List<BpmProcessExecuteItem> items = entered(approve);
		assertEquals(2, items.size());
		assertEquals(BpmExecuteStatus.FORWARD, items.get(0).getStatus());
		BpmProcessExecuteItem forwarded = items.get(1);
		assertEquals(BpmExecuteStatus.ACTIVE, forwarded.getStatus());
		assertEquals(marko.getId(), forwarded.getTaskUser().getId());
		assertEquals(first.getId(), forwarded.getParent().getId());
		assertEquals("task/" + forwarded.getId(), notificationsOf(marko).getFirst().getUrl());
		assertTrue(updates.isEmpty(), "forwarding does not touch the record");
		assertFalse(procedures.contains("call invoice_approved(?) " + first.getId()));
		assertTrue(run().getActive());
	}

	@Test
	void theForwardedTaskIsAnsweredLikeTheFirstOne() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		BpmItem pay = task("Pay the invoice", ana);
		link(approve, pay, true);
		start();
		answer(only(approve), ana, BpmResponseStatus.FORWARD, marko, null);
		BpmProcessExecuteItem forwarded = entered(approve).get(1);

		answer(forwarded, marko, BpmResponseStatus.ACCEPT, null, null);

		assertEquals(BpmExecuteStatus.ACCEPT, forwarded.getStatus());
		assertEquals(BpmExecuteStatus.ACTIVE, only(pay).getStatus());
	}

	@Test
	void forwardNeedsAPerson() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		start();
		CommonException exception = assertThrows(CommonException.class,
				() -> answer(only(approve), ana, BpmResponseStatus.FORWARD, null, null));
		assertEquals("noForewardUserChoosed", exception.getInMessage());
	}

	@Test
	void forwardToAnInactivePersonIsRefused() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		start();
		CommonException exception = assertThrows(CommonException.class,
				() -> answer(only(approve), ana, BpmResponseStatus.FORWARD, petar, null));
		assertEquals("noUserFound", exception.getInMessage());
	}

	@Test
	void onlyThePersonOfTheTaskMayAnswerIt() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		start();
		CommonException exception = assertThrows(CommonException.class,
				() -> answer(only(approve), marko, BpmResponseStatus.ACCEPT, null, null));
		assertEquals("taskHasNoAssigedUser", exception.getInMessage());
		assertEquals(BpmExecuteStatus.ACTIVE, only(approve).getStatus());
	}

	@Test
	void aTaskThatIsAnsweredCannotBeAnsweredAgain() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		BpmItem pay = task("Pay the invoice", marko);
		link(approve, pay, true);
		start();
		BpmProcessExecuteItem task = only(approve);
		answer(task, ana, BpmResponseStatus.ACCEPT, null, null);

		CommonException exception = assertThrows(CommonException.class,
				() -> answer(task, ana, BpmResponseStatus.REJECT, null, null));
		assertEquals("taskIsNotActive", exception.getInMessage());
		assertEquals(1, entered(pay).size());
	}

	@Test
	void aStepAfterTwoBranchesWaitsForBothWhenItAsksForTwo() throws Exception {
		BpmItem split = procedure("Send for checking", "invoice_split", false);
		BpmItem legal = procedure("Legal check", "invoice_legal", false);
		BpmItem money = procedure("Money check", "invoice_money", false);
		BpmItem join = procedure("Book the invoice", "invoice_book", true);
		link(split, legal, true);
		link(split, money, true);
		link(legal, join, true);
		link(money, join, true);
		atLeast(join, 2);
		start();

		BpmProcessExecuteItem booked = only(join);
		assertEquals(BpmExecuteStatus.END, booked.getStatus());
		assertEquals(1, procedures.stream().filter(a -> a.startsWith("call invoice_book")).count(),
				"the step after both branches runs once");
		assertTrue(procedures.indexOf("call invoice_money(?) " + only(money).getId()) < procedures
				.indexOf("call invoice_book(?) " + booked.getId()), "and only after the second branch");
		assertFalse(run().getActive());
	}

	@Test
	void aStepAfterTwoBranchesThatAsksForOneRunsOnce() throws Exception {
		BpmItem split = procedure("Send for checking", "invoice_split", false);
		BpmItem legal = procedure("Legal check", "invoice_legal", false);
		BpmItem money = procedure("Money check", "invoice_money", false);
		BpmItem join = procedure("Book the invoice", "invoice_book", true);
		link(split, legal, true);
		link(split, money, true);
		link(legal, join, true);
		link(money, join, true);
		start();

		assertEquals(1, entered(join).size(), "the second branch does not enter it again");
	}

	private void assertClosedOnce() {
		assertFalse(run().getActive(), "the record is not locked any more");
		assertNotNull(run().getEndTime());
		assertEquals(1, procedures.stream().filter(a -> a.startsWith("call invoice_closed")).count(),
				"the end procedure runs once");
	}

	@Test
	void aRunWhoseFirstStepIsSkippedEnds() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		skipped(approve);
		start();

		assertEquals(BpmExecuteStatus.SKIPPED, only(approve).getStatus());
		assertTrue(notificationsOf(ana).isEmpty(), "nobody is told about a skipped task");
		assertClosedOnce();
	}

	@Test
	void aRunEndsWhenEveryStepAfterTheAnswerIsSkipped() throws Exception {
		BpmItem approve = task("Approve the invoice", ana);
		BpmItem director = task("Approve a large invoice", marko);
		link(approve, director, true);
		skipped(director);
		start();
		assertTrue(run().getActive());
		answer(only(approve), ana, BpmResponseStatus.ACCEPT, null, null);

		assertEquals(BpmExecuteStatus.ACCEPT, only(approve).getStatus());
		assertEquals(BpmExecuteStatus.SKIPPED, only(director).getStatus());
		assertClosedOnce();
	}

	@Test
	void aSkippedStepLeavesTheOtherBranchRunning() throws Exception {
		BpmItem legal = task("Legal check", ana);
		BpmItem money = task("Money check", marko);
		skipped(legal);
		start();

		assertEquals(BpmExecuteStatus.ACTIVE, only(money).getStatus());
		assertTrue(run().getActive());
		answer(only(money), marko, BpmResponseStatus.ACCEPT, null, null);
		assertClosedOnce();
	}

	@Test
	void theFirstOfTwoTasksDoesNotEndTheOtherWhileAStepWaitsForBoth() throws Exception {
		BpmItem legal = task("Legal check", ana);
		BpmItem money = task("Money check", marko);
		BpmItem join = procedure("Book the invoice", "invoice_book", true);
		link(legal, join, true);
		link(money, join, true);
		atLeast(join, 2);
		start();
		answer(only(legal), ana, BpmResponseStatus.ACCEPT, null, null);

		assertTrue(entered(join).isEmpty());
		assertEquals(BpmExecuteStatus.ACTIVE, only(money).getStatus());
		assertTrue(run().getActive());

		answer(only(money), marko, BpmResponseStatus.ACCEPT, null, null);
		assertEquals(BpmExecuteStatus.END, only(join).getStatus());
		assertClosedOnce();
	}

	@Test
	void aRunEndsWhenAStepWaitsForABranchThatWasSkipped() throws Exception {
		BpmItem legal = task("Legal check", ana);
		BpmItem money = task("Money check", marko);
		BpmItem join = procedure("Book the invoice", "invoice_book", true);
		link(legal, join, true);
		link(money, join, true);
		atLeast(join, 2);
		skipped(money);
		start();
		answer(only(legal), ana, BpmResponseStatus.ACCEPT, null, null);

		assertTrue(entered(join).isEmpty(), "one step is not enough for it");
		assertClosedOnce();
	}

	@Test
	void aStepThatFailsStopsTheRunWithTheReasonAndWithoutTheEndProcedure() throws Exception {
		BpmItem book = procedure("Book the invoice", "invoice_book", false);
		BpmItem archive = procedure("Archive", "invoice_archive", true);
		link(book, archive, true);
		failingProcedure = "invoice_book";
		start();

		BpmProcessExecuteItem failed = only(book);
		assertEquals(BpmExecuteStatus.ERROR, failed.getStatus());
		assertEquals("theProcedureFailed", failed.getError(),
				"the message as the mapper gives it (an unknown key stays as it is)");
		assertNotNull(failed.getBodyError());
		assertEquals(List.of("rollback"), rollbacks, "what the step did is rolled back to its savepoint");
		assertTrue(entered(archive).isEmpty());
		BpmProcessExecute run = run();
		assertFalse(run.getActive());
		assertFalse(procedures.contains("call invoice_closed(?) " + run.getId()),
				"a run that failed does not call the end procedure");
	}

	@Test
	void aNotificationStepWritesToEveryActivePersonAndSendsOneMail() throws Exception {
		BpmItem tell = step("Tell the accountants", BpmExecuteType.SEND_NOTIFICATION, null, null, true);
		tell.setMailSubject("Invoice is approved");
		tell.setMailBody("The invoice is approved.");
		for (AppUser user : List.of(ana, marko, petar)) {
			BpmItemMailReceiveDTO receiver = new BpmItemMailReceiveDTO();
			receiver.setBpmItemId(tell.getId());
			receiver.setAppUserId(user.getId());
			StaticData.bpmItemMaisReceives.add(receiver);
		}
		start();

		assertEquals(BpmExecuteStatus.END, only(tell).getStatus());
		assertEquals(1, notificationsOf(ana).size());
		assertEquals(1, notificationsOf(marko).size());
		assertTrue(notificationsOf(petar).isEmpty(), "an inactive person gets nothing");
		assertEquals(1, mails.size());
		assertEquals("ana@example.com, marko@example.com", mails.getFirst()[1]);
		assertEquals("Invoice is approved", mails.getFirst()[2]);
		assertFalse(run().getActive());
	}
}
