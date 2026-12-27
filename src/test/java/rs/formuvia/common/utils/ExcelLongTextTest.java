package rs.formuvia.common.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import rs.formuvia.database.enums.ColumnType;

/**
 * A cell of Excel holds at most 32,767 characters: one longer text is cut, so it
 * does not stop the export of the whole table.
 */
class ExcelLongTextTest {

	private static final int LIMIT = SpreadsheetVersion.EXCEL2007.getMaxTextLength();

	@Test
	void aTextLongerThanACellIsCut() throws Exception {
		String text = "a".repeat(LIMIT + 1);
		String written = write(text);
		assertTrue(written.length() <= LIMIT);
		assertTrue(written.startsWith(text.substring(0, LIMIT - 3)));
	}

	@Test
	void aTextThatFitsStaysWhole() throws Exception {
		String text = "a".repeat(LIMIT);
		assertEquals(text, write(text));
		assertEquals("Alfa d.o.o.", write("Alfa d.o.o."));
	}

	private static String write(String text) throws Exception {
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			return ExcelUtils.createCell(workbook, workbook.createSheet().createRow(0), 0, ColumnType.STRING, null,
					text, null, null).getStringCellValue();
		}
	}

}
