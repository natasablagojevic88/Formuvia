package rs.formuvia.model.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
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

import rs.formuvia.common.service.ResourceBundleService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.model.dto.ModelColumnDTO;
import rs.formuvia.utils.StaticData;

/**
 * A required field that comes empty with a new record takes the value of its default value query
 * (REST API, RabbitMQ and Excel have no form that would fill it in); without one it is refused.
 */
class RequiredFieldDefaultTest {

	private static final String LANGUAGE = "default.language";

	private final Map<String, List<Object>> answers = new HashMap<>();
	private final List<String> asked = new ArrayList<>();
	private final Map<Field, Object> before = new HashMap<>();
	private String languageBefore;

	@BeforeEach
	void setUp() throws Exception {
		languageBefore = StaticData.appProperties.getProperty(LANGUAGE);
		StaticData.appProperties.setProperty(LANGUAGE, "en-US");
		DatabaseService database = (DatabaseService) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class[] { DatabaseService.class }, (_, method, args) -> {
					if (!method.getName().equals("executeNativeQuery"))
						throw new UnsupportedOperationException(method.getName());
					asked.add((String) args[0]);
					return answers.get(args[0]);
				});
		for (Class<?> owner : List.of(UpdateObject.class, CreateForm.class)) {
			Field field = owner.getDeclaredField("databaseService");
			field.setAccessible(true);
			before.put(field, field.get(null));
			field.set(null, database);
		}
	}

	@AfterEach
	void tearDown() throws Exception {
		for (Map.Entry<Field, Object> entry : before.entrySet())
			entry.getKey().set(null, entry.getValue());
		if (languageBefore == null)
			StaticData.appProperties.remove(LANGUAGE);
		else
			StaticData.appProperties.setProperty(LANGUAGE, languageBefore);
	}

	@Test
	void anEmptyRequiredFieldOfANewRecordTakesTheDefaultValue() throws Exception {
		answers.put("select 'NEW'", List.of("NEW"));
		LinkedHashMap<String, Object> record = new LinkedHashMap<>();
		check(record, column("status", "select 'NEW'"));
		assertEquals("NEW", record.get("status"));
	}

	@Test
	void aValueThatWasSentIsKeptAndTheQueryDoesNotRun() throws Exception {
		LinkedHashMap<String, Object> record = new LinkedHashMap<>(Map.of("status", "PAID"));
		check(record, column("status", "select 'NEW'"));
		assertEquals("PAID", record.get("status"));
		assertTrue(asked.isEmpty());
	}

	@Test
	void withoutADefaultValueTheFieldIsRefused() {
		refused(new LinkedHashMap<>(), column("number", null));
	}

	@Test
	void theFieldsAfterTheOneFilledInAreCheckedToo() {
		answers.put("select 'NEW'", List.of("NEW"));
		refused(new LinkedHashMap<>(), column("status", "select 'NEW'"), column("number", null));
	}

	@Test
	void aDefaultValueThatGivesNothingIsNoValue() {
		answers.put("select null", Arrays.asList((Object) null));
		refused(new LinkedHashMap<>(), column("status", "select null"));
		answers.put("select 1 where false", List.of());
		refused(new LinkedHashMap<>(), column("status", "select 1 where false"));
	}

	@Test
	void aRequiredFieldClearedOnAnExistingRecordIsRefused() {
		answers.put("select 'NEW'", List.of("NEW"));
		refused(new LinkedHashMap<>(Map.of("id", UUID.randomUUID().toString())), column("status", "select 'NEW'"));
	}

	private static void refused(LinkedHashMap<String, Object> record, ModelColumnDTO... columns) {
		CommonException refusal = assertThrows(CommonException.class, () -> check(record, columns));
		assertEquals("fieldRequired", refusal.getInMessage());
	}

	private static void check(LinkedHashMap<String, Object> record, ModelColumnDTO... columns) throws Exception {
		ResourceBundleService texts = key -> key;
		UpdateObject update = new UpdateObject(null, record, UUID.randomUUID(), false, false);
		Field service = UpdateObject.class.getDeclaredField("resourceBundleService");
		service.setAccessible(true);
		service.set(update, texts);
		Method method = Arrays.stream(UpdateObject.class.getDeclaredMethods())
				.filter(a -> a.getName().equals("checkObject")).findFirst().orElseThrow();
		method.setAccessible(true);
		Object[] arguments = Arrays.stream(method.getParameterTypes()).map(type -> type == List.class ? List.of(columns)
				: type == LinkedHashMap.class ? record : type == ResourceBundleService.class ? texts : null).toArray();
		try {
			method.invoke(update, arguments);
		} catch (InvocationTargetException e) {
			throw (Exception) e.getCause();
		}
	}

	private static ModelColumnDTO column(String code, String defaultValueSql) {
		ModelColumnDTO column = new ModelColumnDTO();
		column.setCode(code);
		column.setName(code);
		column.setNullable(false);
		column.setDefaultValueSql(defaultValueSql);
		return column;
	}

}
