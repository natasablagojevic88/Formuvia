package rs.formuvia.model.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.servlet.http.HttpServletRequest;
import rs.formuvia.bpm.utils.ExecuteProcess;
import rs.formuvia.common.service.impl.CommonServiceImpl;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.model.dto.ModelDTO;
import rs.formuvia.model.enums.ModelType;
import rs.formuvia.utils.StaticData;

/**
 * A process that runs on a record locks everything under it as well: invoice - item - serial
 * number, any number of levels. A record cannot be deleted either while a
 * process runs on something under it, because that would be deleted with it.
 */
class ProcessOverParentsTest {

	private final ModelDTO menu = model(null, ModelType.MENU, null);
	private final ModelDTO invoice = model(menu, ModelType.TABLE, "invoice");
	private final ModelDTO item = model(invoice, ModelType.TABLE, "invoice_item");
	private final ModelDTO serial = model(item, ModelType.TABLE, "serial_number");

	private final UUID invoiceRow = UUID.randomUUID();
	private final UUID itemRow = UUID.randomUUID();
	private final UUID serialRow = UUID.randomUUID();

	private final Map<UUID, UUID> parents = new HashMap<>(Map.of(itemRow, invoiceRow, serialRow, itemRow));
	/** record -> table a process runs on */
	private final Map<UUID, UUID> running = new HashMap<>();

	private final List<String> queries = new ArrayList<>();

	private List<ModelDTO> modelsBefore;
	private final Map<Field, Object> servicesBefore = new HashMap<>();

	@BeforeEach
	void setUp() throws Exception {
		modelsBefore = StaticData.models;
		StaticData.models = new ArrayList<>(List.of(menu, invoice, item, serial));

		DatabaseService database = (DatabaseService) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class[] { DatabaseService.class }, (_, method, args) -> switch (method.getName()) {
				case "exists" -> isRunning((DatabaseParameter) args[0]);
				case "executeNativeQuery" -> answer((String) args[0], (Map<?, ?>) args[1]);
				default -> throw new UnsupportedOperationException(method.getName());
				});
		for (Class<?> owner : List.of(UpdateObject.class, ExecuteProcess.class)) {
			Field field = owner.getDeclaredField("databaseService");
			field.setAccessible(true);
			servicesBefore.put(field, field.get(null));
			field.set(null, database);
		}
	}

	@AfterEach
	void tearDown() throws Exception {
		StaticData.models = modelsBefore;
		for (Map.Entry<Field, Object> entry : servicesBefore.entrySet())
			entry.getKey().set(null, entry.getValue());
	}

	@Test
	void nothingIsLockedWithoutAProcess() {
		assertFalse(locked(invoice, invoiceRow, null));
		assertFalse(locked(serial, serialRow, null));
	}

	@Test
	void theRecordItselfIsLocked() {
		running.put(invoiceRow, invoice.getId());
		assertTrue(locked(invoice, invoiceRow, null));
	}

	@Test
	void aProcessOnTheInvoiceLocksItsItemsAndWhatIsUnderThem() {
		running.put(invoiceRow, invoice.getId());
		assertTrue(locked(item, itemRow, null));
		assertTrue(locked(serial, serialRow, null));
	}

	@Test
	void aNewRecordIsLockedByTheOneItIsAddedTo() {
		running.put(invoiceRow, invoice.getId());
		assertTrue(locked(item, null, invoiceRow));
		assertTrue(locked(serial, null, itemRow));
		assertFalse(locked(item, null, UUID.randomUUID()));
	}

	@Test
	void aProcessOnAnItemDoesNotLockTheInvoiceAboveIt() {
		running.put(itemRow, item.getId());
		assertFalse(locked(invoice, invoiceRow, null));
		assertTrue(locked(serial, serialRow, null));
	}

	@Test
	void aProcessOnAnItemStopsTheInvoiceFromBeingDeleted() {
		assertFalse(runsUnder(invoice, invoiceRow));
		running.put(itemRow, item.getId());
		assertTrue(runsUnder(invoice, invoiceRow));
		assertFalse(runsUnder(item, itemRow), "only what is under the record counts here");
	}

	@Test
	void aProcessSeveralLevelsDownIsFound() {
		running.put(serialRow, serial.getId());
		assertTrue(runsUnder(invoice, invoiceRow));
		assertTrue(runsUnder(item, itemRow));
	}

	@Test
	void aProcessUnderAnotherInvoiceDoesNotCount() {
		UUID otherInvoice = UUID.randomUUID();
		UUID otherItem = UUID.randomUUID();
		parents.put(otherItem, otherInvoice);
		running.put(otherItem, item.getId());
		assertFalse(runsUnder(invoice, invoiceRow));
		assertTrue(runsUnder(invoice, otherInvoice));
	}

	@Test
	void theRowsOfOneTableAreAskedForAtOnce() {
		for (int i = 0; i < 50; i++)
			parents.put(UUID.randomUUID(), invoiceRow);
		assertFalse(runsUnder(invoice, invoiceRow));
		assertEquals(4, queries.size(), "rows and process for each of the two subtables");
	}

	@Test
	void nothingIsAskedBelowATableWithoutRows() {
		assertFalse(runsUnder(invoice, UUID.randomUUID()));
		assertEquals(1, queries.size(), "an empty list would go to the database as text[], which is not comparable to uuid");
	}

	@Test
	void aParentThatIsNotAnIdentifierIsNoParent() {
		LinkedHashMap<String, Object> body = new LinkedHashMap<>();
		assertNull(UpdateObject.findParentIdFromBody(body));
		body.put("parent", invoiceRow);
		assertEquals(invoiceRow, UpdateObject.findParentIdFromBody(body));
		// a table under a menu has no parent record, so whatever comes under that name is left alone
		body.put("parent", "text");
		assertNull(UpdateObject.findParentIdFromBody(body));
	}

	private Boolean locked(ModelDTO model, UUID row, UUID parent) {
		return UpdateObject.processRunningWithParents(model.getId(), row, parent, null);
	}

	private Boolean runsUnder(ModelDTO model, UUID row) {
		queries.clear();
		return UpdateObject.processRunningInChildren(model.getId(), row, new CommonServiceImpl((HttpServletRequest) null),
				null);
	}

	private List<?> answer(String query, Map<?, ?> parameters) {
		queries.add(query);
		if (query.startsWith("select exists")) {
			List<Object> rows = Arrays.asList((Object[]) parameters.get(2));
			return List.of(running.entrySet().stream()
					.anyMatch(a -> a.getValue().equals(parameters.get(1)) && rows.contains(a.getKey())));
		}
		if (query.startsWith("select id")) {
			assertTrue(query.matches("select id from (invoice_item|serial_number) where parent = ANY\\(\\?\\)"), query);
			List<Object> above = Arrays.asList((Object[]) parameters.get(1));
			UUID table = query.contains("invoice_item") ? item.getId() : serial.getId();
			return parents.entrySet().stream().filter(a -> above.contains(a.getValue())).map(Map.Entry::getKey)
					.filter(a -> !a.equals(serialRow) || table.equals(serial.getId())).toList();
		}
		return parentOf(query, parameters);
	}

	private Boolean isRunning(DatabaseParameter parameter) {
		Map<String, String> filters = new HashMap<>();
		parameter.getFilters().forEach(a -> filters.put(a.getField(), a.getField1()));
		UUID table = running.get(UUID.fromString(filters.get("dataId")));
		return table != null && table.toString().equals(filters.get("modelModelId"));
	}

	private List<UUID> parentOf(String query, Map<?, ?> parameters) {
		assertTrue(query.matches("select parent from (invoice_item|serial_number) where id = \\?"), query);
		UUID parent = parents.get(parameters.get(1));
		return parent == null ? List.of() : List.of(parent);
	}

	private static ModelDTO model(ModelDTO parent, ModelType type, String code) {
		ModelDTO model = new ModelDTO();
		model.setId(UUID.randomUUID());
		model.setParentId(parent == null ? null : parent.getId());
		model.setType(type);
		model.setCode(code);
		return model;
	}

}
