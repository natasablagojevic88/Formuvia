package rs.formuvia.model.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.function.Consumer;

import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import rs.formuvia.database.enums.ColumnType;

/**
 * What the import takes out of a cell of an Excel file. Excel keeps every
 * number as a decimal one, so a number in a text column must not end with ".0".
 * The file is really written and read again.
 */
class ExcelImportTest {

	@Test
	void aWholeNumberInATextColumnHasNoDecimals() throws Exception {
		assertEquals("2026001", read(cell -> cell.setCellValue(2026001), ColumnType.STRING));
		assertEquals("11000", read(cell -> cell.setCellValue(11000), ColumnType.STRING));
		assertEquals("0", read(cell -> cell.setCellValue(0), ColumnType.STRING));
	}

	@Test
	void aLongNumberIsWrittenInFull() throws Exception {
		assertEquals("160000000012345", read(cell -> cell.setCellValue(160000000012345d), ColumnType.STRING));
	}

	@Test
	void decimalsAreKept() throws Exception {
		assertEquals("12.5", read(cell -> cell.setCellValue(12.5), ColumnType.STRING));
		assertEquals("-0.07", read(cell -> cell.setCellValue(-0.07), ColumnType.STRING));
	}

	@Test
	void textStaysAsItIsWithItsZeros() throws Exception {
		assertEquals("011", read(cell -> cell.setCellValue("011"), ColumnType.STRING));
		assertEquals("2026001.0", read(cell -> cell.setCellValue("2026001.0"), ColumnType.STRING));
	}

	@Test
	void aNumberInANumericColumnAndAnEmptyCell() throws Exception {
		assertEquals(new BigDecimal("12.5"), read(cell -> cell.setCellValue(12.5), ColumnType.BIGDECIMAL));
		assertEquals(5, read(cell -> cell.setCellValue(5), ColumnType.INTEGER));
		assertNull(read(_ -> {
		}, ColumnType.STRING));
	}

	private static Object read(Consumer<XSSFCell> write, ColumnType columnType) throws Exception {
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			write.accept(workbook.createSheet("import").createRow(0).createCell(0));
			workbook.write(file);
		}
		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(file.toByteArray()))) {
			Method method = ModelTemplateUpload.class.getDeclaredMethod("getCellValue", XSSFCell.class,
					ColumnType.class);
			method.setAccessible(true);
			return method.invoke(new ModelTemplateUpload(null, null, null, null, null, false),
					workbook.getSheetAt(0).getRow(0).getCell(0), columnType);
		}
	}

}
