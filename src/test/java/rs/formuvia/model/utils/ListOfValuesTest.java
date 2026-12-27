package rs.formuvia.model.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rs.formuvia.common.dto.ComboboxDTO;
import rs.formuvia.database.service.DatabaseService;

/**
 * The list of values of a field (value, name): a row without a name must not
 * stop the whole form from opening. The database is a proxy.
 */
class ListOfValuesTest {

	private static final List<Object[]> ROWS = Arrays.asList(new Object[] { 1, "Alfa" }, new Object[] { 2, null },
			new Object[] { 3, "Beta" });

	private Field field;
	private Object databaseBefore;

	@BeforeEach
	void setUp() throws Exception {
		field = CreateForm.class.getDeclaredField("databaseService");
		field.setAccessible(true);
		databaseBefore = field.get(null);
		field.set(null, Proxy.newProxyInstance(DatabaseService.class.getClassLoader(),
				new Class<?>[] { DatabaseService.class }, (_, _, _) -> ROWS));
	}

	@AfterEach
	void tearDown() throws Exception {
		field.set(null, databaseBefore);
	}

	@Test
	void aRowWithoutANameStaysInTheList() {
		List<ComboboxDTO> list = CreateForm.createListOfValues("select id, name from partner", null, key -> key);
		assertEquals(List.of(1, 2, 3), list.stream().map(ComboboxDTO::getValue).toList());
		assertEquals(List.of("Alfa", "", "Beta"), list.stream().map(ComboboxDTO::getOption).toList());
	}

}
