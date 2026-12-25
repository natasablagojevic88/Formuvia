package rs.formuvia.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.entity.RestApi;
import rs.formuvia.common.enums.TrackAction;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.NoDataFoundException;
import rs.formuvia.exceptions.WebhookUnauthorizeException;
import rs.formuvia.model.entity.Model;
import rs.formuvia.model.utils.DeleteObject;
import rs.formuvia.model.utils.ObjectRow;
import rs.formuvia.model.utils.UpdateObject;
import rs.formuvia.report.entity.Report;
import rs.formuvia.report.utils.ExecuteReportJson;

/**
 * A call of another system with a REST API key (POST, PUT and DELETE on
 * /execute/rest-api/{key}): the key must be known and its Bearer value right; a
 * key of a JSON report only runs the report (POST); a key of a table does only
 * what its rights allow, a new record comes without an id, a change names the
 * record and keeps every column it does not send, and a delete names the record
 * in the address. The key does not ask for the roles of the table. The
 * database is a proxy that keeps what was asked of it and answers with a
 * made-up row; the record itself is not written here (UpdateObject,
 * DeleteObject).
 */
class ExecuteRestApiTest {

	private static final String TOKEN = "k3y-for-tests-only";
	private static final String HEADER_KEY = "webhook.cert.header";

	private final UUID keyId = UUID.randomUUID();
	private final UUID modelId = UUID.randomUUID();
	private final UUID reportId = UUID.randomUUID();
	private final UUID recordId = UUID.randomUUID();

	private RestApi key;
	private String authorization = "Bearer " + TOKEN;
	private final List<Object> executed = new ArrayList<>();
	private final LinkedHashMap<String, Object> currentRow = new LinkedHashMap<>();
	private final LinkedHashMap<String, Object> savedRow = new LinkedHashMap<>();

	private DatabaseService databaseBefore;
	private String headerBefore;

	private final DatabaseService database = (DatabaseService) Proxy.newProxyInstance(
			DatabaseService.class.getClassLoader(), new Class<?>[] { DatabaseService.class },
			(_, method, args) -> switch (method.getName()) {
			case "findById" -> {
				if (key == null || !key.getId().equals(args[0]))
					throw new NoDataFoundException((UUID) args[0], RestApi.class);
				yield key;
			}
			case "executeQuery" -> {
				executed.add(args[0]);
				yield switch (args[0]) {
				case ObjectRow _ -> new LinkedHashMap<>(currentRow);
				case UpdateObject _ -> savedRow;
				case ExecuteReportJson _ -> Response.ok("{\"total\":\"3\"}").build();
				default -> null;
				};
			}
			default -> throw new UnsupportedOperationException(method.getName());
			});

	private final HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(
			HttpServletRequest.class.getClassLoader(), new Class<?>[] { HttpServletRequest.class },
			(_, method, args) -> switch (method.getName()) {
			case "getHeader" -> "Authorization".equalsIgnoreCase((String) args[0]) ? authorization : null;
			default -> null;
			});

	@BeforeEach
	void useTheProxy() throws Exception {
		Field field = ExecuteRestApi.class.getDeclaredField("databaseService");
		field.setAccessible(true);
		databaseBefore = (DatabaseService) field.get(null);
		field.set(null, database);
		headerBefore = StaticData.appProperties.getProperty(HEADER_KEY);
		StaticData.appProperties.setProperty(HEADER_KEY, "");
		currentRow.put("id", recordId.toString());
		currentRow.put("number", "2026-001");
		currentRow.put("amount", "10.00");
		currentRow.put("note", "first");
		savedRow.put("id", recordId.toString());
	}

	@AfterEach
	void restore() throws Exception {
		Field field = ExecuteRestApi.class.getDeclaredField("databaseService");
		field.setAccessible(true);
		field.set(null, databaseBefore);
		if (headerBefore == null)
			StaticData.appProperties.remove(HEADER_KEY);
		else
			StaticData.appProperties.setProperty(HEADER_KEY, headerBefore);
	}

	private void tableKey(boolean canInsert, boolean canUpdate, boolean canDelete) {
		key = new RestApi();
		key.setId(keyId);
		key.setBearerToken(TOKEN);
		key.setUseCertificate(false);
		Model model = new Model();
		model.setId(modelId);
		key.setModel(model);
		key.setCanInsert(canInsert);
		key.setCanUpdate(canUpdate);
		key.setCanDelete(canDelete);
	}

	private void reportKey() {
		key = new RestApi();
		key.setId(keyId);
		key.setBearerToken(TOKEN);
		key.setUseCertificate(false);
		Report report = new Report();
		report.setId(reportId);
		key.setReport(report);
		key.setCanInsert(false);
		key.setCanUpdate(false);
		key.setCanDelete(false);
	}

	private static LinkedHashMap<String, Object> body(Object... pairs) {
		LinkedHashMap<String, Object> body = new LinkedHashMap<>();
		for (int i = 0; i < pairs.length; i += 2)
			body.put((String) pairs[i], pairs[i + 1]);
		return body;
	}

	private Response call(TrackAction action, LinkedHashMap<String, Object> body, UUID dataId) throws Exception {
		return new ExecuteRestApi(request, keyId, body, action, dataId).execute(null);
	}

	private void refused(String message, TrackAction action, LinkedHashMap<String, Object> body, UUID dataId) {
		CommonException exception = assertThrows(CommonException.class, () -> call(action, body, dataId));
		assertEquals(message, exception.getInMessage());
		assertTrue(executed.isEmpty(), "a refused call reaches nothing");
	}

	private static Object field(Object owner, String name) throws Exception {
		Field field = owner.getClass().getDeclaredField(name);
		field.setAccessible(true);
		return field.get(owner);
	}

	@Test
	void aKeyThatDoesNotExistIsUnauthorized() {
		tableKey(true, true, true);
		key.setId(UUID.randomUUID());
		assertThrows(WebhookUnauthorizeException.class, () -> call(TrackAction.INSERT, body("number", "1"), null));
		assertTrue(executed.isEmpty());
	}

	@Test
	void aWrongBearerValueIsUnauthorized() {
		tableKey(true, true, true);
		authorization = "Bearer " + TOKEN + "x";
		assertThrows(WebhookUnauthorizeException.class, () -> call(TrackAction.INSERT, body("number", "1"), null));
		authorization = TOKEN;
		assertThrows(WebhookUnauthorizeException.class, () -> call(TrackAction.INSERT, body("number", "1"), null));
		assertTrue(executed.isEmpty());
	}

	@Test
	void theKeyOfAReportRunsTheReportWithTheBodyAsItsParameters() throws Exception {
		reportKey();
		Response response = call(TrackAction.INSERT, body("from", "2026-12-01"), null);

		assertEquals("{\"total\":\"3\"}", response.getEntity());
		ExecuteReportJson report = assertInstanceOf(ExecuteReportJson.class, executed.getFirst());
		assertEquals(reportId, field(report, "reportId"));
		assertEquals(body("from", "2026-12-01"), field(report, "parameters"));
	}

	@Test
	void theKeyOfAReportWithoutABodyRunsItWithoutParameters() throws Exception {
		reportKey();
		call(TrackAction.INSERT, null, null);
		assertEquals(new LinkedHashMap<>(), field(executed.getFirst(), "parameters"));
	}

	@Test
	void theKeyOfAReportDoesNotChangeOrDelete() {
		reportKey();
		refused("restApiActionNotAllowed", TrackAction.UPDATE, body("id", recordId.toString()), null);
		refused("restApiActionNotAllowed", TrackAction.DELETE, null, recordId);
	}

	@Test
	void aNewRecordGoesToTheTableOfTheKeyWithoutAskingForRoles() throws Exception {
		tableKey(true, false, false);
		Response response = call(TrackAction.INSERT, body("number", "2026-002"), null);

		assertEquals(savedRow, response.getEntity(), "the answer is the record as the table saved it");
		UpdateObject update = assertInstanceOf(UpdateObject.class, executed.getFirst());
		assertEquals(modelId, field(update, "modelId"));
		assertEquals(body("number", "2026-002"), field(update, "object"));
		assertEquals(false, field(update, "checkRole"), "the key itself is the permission");
	}

	@Test
	void eachActionNeedsItsRight() {
		tableKey(false, true, true);
		refused("restApiActionNotAllowed", TrackAction.INSERT, body("number", "1"), null);
		tableKey(true, false, true);
		refused("restApiActionNotAllowed", TrackAction.UPDATE, body("id", recordId.toString()), null);
		tableKey(true, true, false);
		refused("restApiActionNotAllowed", TrackAction.DELETE, null, recordId);
	}

	@Test
	void aNewRecordMayNotBringAnId() {
		tableKey(true, true, true);
		refused("restApiNotAllowInsert", TrackAction.INSERT, body("id", recordId.toString(), "number", "1"), null);
	}

	@Test
	void aChangeMustNameTheRecord() {
		tableKey(true, true, true);
		refused("restApiNotAllowUpdate", TrackAction.UPDATE, body("amount", "20.00"), null);
	}

	@Test
	void aChangeKeepsEveryColumnItDoesNotSend() throws Exception {
		tableKey(false, true, false);
		call(TrackAction.UPDATE, body("id", recordId.toString(), "amount", "20.00", "note", null), null);

		ObjectRow read = assertInstanceOf(ObjectRow.class, executed.get(0));
		assertEquals(recordId, field(read, "id"));
		assertEquals(false, field(read, "checkRole"));
		UpdateObject update = assertInstanceOf(UpdateObject.class, executed.get(1));
		assertEquals(body("id", recordId.toString(), "amount", "20.00", "note", null, "number", "2026-001"),
				field(update, "object"),
				"what is sent wins, also an empty value; what is not sent stays as it was");
	}

	@Test
	void aDeleteNamesTheRecordInTheAddress() throws Exception {
		tableKey(false, false, true);
		refused("restApiDataIdIsNull", TrackAction.DELETE, null, null);

		Response response = call(TrackAction.DELETE, null, recordId);
		assertEquals(204, response.getStatus());
		DeleteObject delete = assertInstanceOf(DeleteObject.class, executed.getFirst());
		assertEquals(recordId, field(delete, "id"));
		assertEquals(modelId, field(delete, "modelId"));
		assertEquals(false, field(delete, "checkRole"));
	}

	@Test
	void aNewRecordOrAChangeNeedsABody() {
		tableKey(true, true, true);
		refused("restApiNoBodyFound", TrackAction.INSERT, null, null);
		refused("restApiNoBodyFound", TrackAction.UPDATE, null, null);
	}

	@Test
	void theKeyIsCheckedBeforeTheRightsAreLookedAt() {
		tableKey(false, false, false);
		authorization = null;
		assertThrows(WebhookUnauthorizeException.class, () -> call(TrackAction.INSERT, body("number", "1"), null));
		assertFalse(executed.stream().findAny().isPresent());
	}
}
