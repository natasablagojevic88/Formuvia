package rs.formuvia.model.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rs.formuvia.bpm.utils.ExecuteProcess;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.model.dto.ModelDTO;
import rs.formuvia.model.enums.ModelType;
import rs.formuvia.utils.StaticData;

/**
 * A process that runs on a record locks everything under it as well: invoice - item - serial
 * number, any number of levels.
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

	private List<ModelDTO> modelsBefore;
	private final Map<Field, Object> servicesBefore = new HashMap<>();

	@BeforeEach
	void setUp() throws Exception {
		modelsBefore = StaticData.models;
		StaticData.models = new ArrayList<>(List.of(menu, invoice, item, serial));

		DatabaseService database = (DatabaseService) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class[] { DatabaseService.class }, (_, method, args) -> switch (method.getName()) {
				case "exists" -> isRunning((DatabaseParameter) args[0]);
				case "executeNativeQuery" -> parentOf((String) args[0], (Map<?, ?>) args[1]);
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
