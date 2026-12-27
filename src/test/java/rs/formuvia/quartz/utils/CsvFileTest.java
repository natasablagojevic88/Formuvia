package rs.formuvia.quartz.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;

import org.junit.jupiter.api.Test;

import rs.formuvia.database.enums.ColumnType;
import rs.formuvia.quartz.jobs.ReportJob;
import rs.formuvia.report.dto.ReportResultColumnDTO;
import rs.formuvia.report.dto.ReportResultDTO;

/**
 * The CSV file of a job: a value that holds the separator, a quote or a line
 * break stands in quotes, so every row keeps as many columns as the header.
 */
class CsvFileTest {

	@Test
	void plainValuesStandAsTheyAre() throws Exception {
		assertEquals(List.of("Partner;Amount", "Alfa d.o.o.;1250.00", ";5"),
				lines(csv(";", "Partner", "Amount", "Alfa d.o.o.", "1250.00", null, "5")));
	}

	@Test
	void aValueWithTheSeparatorStaysInItsColumn() throws Exception {
		assertEquals(List.of("Partner;Amount", "\"Alfa; Beta d.o.o.\";1250.00"),
				lines(csv(";", "Partner", "Amount", "Alfa; Beta d.o.o.", "1250.00")));
		assertEquals(List.of("Partner|Amount", "Alfa; Beta d.o.o.|1250.00"),
				lines(csv("|", "Partner", "Amount", "Alfa; Beta d.o.o.", "1250.00")), "only the separator of the job counts");
	}

	@Test
	void aQuoteIsDoubled() throws Exception {
		assertEquals(List.of("Partner;Amount", "\"Firma \"\"Alfa\"\"\";5"),
				lines(csv(";", "Partner", "Amount", "Firma \"Alfa\"", "5")));
	}

	@Test
	void aLineBreakStaysInsideTheValue() throws Exception {
		String file = csv(";", "Note", "Amount", "first\nsecond", "5");
		assertEquals("Note;Amount" + System.lineSeparator() + "\"first\nsecond\";5" + System.lineSeparator(), file);
	}

	@Test
	void theNameOfAColumnFollowsTheSameRule() throws Exception {
		assertEquals(List.of("\"Amount; net\";Tax", "1;2"), lines(csv(";", "Amount; net", "Tax", "1", "2")));
	}

	private static List<String> lines(String file) {
		return file.lines().toList();
	}

	private static String csv(String delimiter, String first, String second, String... values) throws Exception {
		ReportResultDTO result = new ReportResultDTO();
		for (String name : List.of(first, second)) {
			ReportResultColumnDTO column = new ReportResultColumnDTO();
			column.setCode(name);
			column.setName(name);
			column.setColumnType(ColumnType.STRING);
			result.getColumns().add(column);
		}
		for (int i = 0; i < values.length; i += 2) {
			LinkedHashMap<String, Object> row = new LinkedHashMap<>();
			row.put(first, values[i]);
			row.put(second, values[i + 1]);
			result.getList().add(row);
		}
		Method method = ReportJob.class.getDeclaredMethod("createCsvFile", ReportResultDTO.class, String.class);
		method.setAccessible(true);
		return new String((byte[]) method.invoke(new ReportJob(), result, delimiter), StandardCharsets.UTF_8);
	}

}
