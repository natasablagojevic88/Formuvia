package rs.formuvia.report.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PGobject;

import rs.formuvia.database.enums.ColumnType;
import rs.formuvia.report.dto.ReportResultDTO;
import rs.formuvia.utils.StaticData;

/**
 * What a query of a report gives for the types of the database: every column
 * has a type, and what Formuvia has no type for (jsonb, an array, interval...)
 * is shown as text. The answer of the database is a proxy.
 */
class ReportColumnTypesTest {

	private static final String DEFAULT_LANGUAGE = "default.language";
	private Object languageBefore;

	@BeforeEach
	void setUp() {
		languageBefore = StaticData.appProperties.put(DEFAULT_LANGUAGE, "en-US");
	}

	@AfterEach
	void tearDown() {
		if (languageBefore == null)
			StaticData.appProperties.remove(DEFAULT_LANGUAGE);
		else
			StaticData.appProperties.put(DEFAULT_LANGUAGE, languageBefore);
	}

	@Test
	void aTypeFormuviaDoesNotKnowIsShownAsText() throws Exception {
		PGobject json = new PGobject();
		json.setType("jsonb");
		json.setValue("{\"a\": 1}");
		ReportResultDTO result = run(PGobject.class, json);
		assertEquals(ColumnType.STRING, result.getColumns().getFirst().getColumnType());
		assertEquals("{\"a\": 1}", result.getList().getFirst().get("k1"));
	}

	@Test
	void anEmptyValueOfSuchATypeStaysEmpty() throws Exception {
		ReportResultDTO result = run(PGobject.class, null);
		assertEquals(ColumnType.STRING, result.getColumns().getFirst().getColumnType(), "a CSV or Excel file asks for it");
		assertNull(result.getList().getFirst().get("k1"));
	}

	@Test
	void theKnownTypesStayAsTheyWere() throws Exception {
		assertEquals("Alfa", run(String.class, "Alfa").getList().getFirst().get("k1"));
		assertEquals(new BigDecimal("184500.00"),
				run(BigDecimal.class, new BigDecimal("184500.00")).getList().getFirst().get("k1"));
		LocalDateTime at = LocalDateTime.of(2026, 12, 27, 10, 15, 42);
		ReportResultDTO result = run(Timestamp.class, Timestamp.valueOf(at));
		assertEquals(ColumnType.LOCALDATETIME, result.getColumns().getFirst().getColumnType());
		assertEquals(at, result.getList().getFirst().get("k1"));
	}

	private interface Answer {
		Object to(String method);
	}

	private static <T> T proxy(Class<T> type, Answer answer) {
		return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type },
				(_, method, _) -> answer.to(method.getName())));
	}

	/** A query with one column and one row. */
	private static ReportResultDTO run(Class<?> columnClass, Object value) throws Exception {
		ResultSetMetaData metaData = proxy(ResultSetMetaData.class, method -> switch (method) {
		case "getColumnCount" -> 1;
		case "getColumnName" -> "data";
		case "getColumnClassName" -> columnClass.getName();
		default -> throw new UnsupportedOperationException(method);
		});
		List<Boolean> rows = new java.util.ArrayList<>(List.of(true, false));
		ResultSet resultSet = proxy(ResultSet.class, method -> switch (method) {
		case "getMetaData" -> metaData;
		case "next" -> rows.removeFirst();
		case "getObject" -> value;
		case "close" -> null;
		default -> throw new UnsupportedOperationException(method);
		});
		PreparedStatement statement = proxy(PreparedStatement.class,
				method -> method.equals("executeQuery") ? resultSet : null);
		Connection connection = proxy(Connection.class, _ -> statement);
		return new ExecuteReportPreview(null, "select data", Map.of()).execute(connection);
	}

}
