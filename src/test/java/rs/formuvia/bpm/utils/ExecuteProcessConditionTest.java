package rs.formuvia.bpm.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import rs.formuvia.common.dto.ComboboxDTO;
import rs.formuvia.model.dto.ModelColumnDTO;
import rs.formuvia.utils.StaticData;

/**
 * What a running process does with the record it runs on (ExecuteProcess): the entry condition of a step
 * (checkItemCondition) gets the columns of the record as ":code" parameters, and the title and text of a notification
 * (changeObjectData) get them as "#code#", a link to a codebook as the description of the chosen row; in the body,
 * which is HTML, a value is escaped so that it shows as written. The user guide
 * (developers/processes-sql) describes both; the database is MemoryDatabase, which returns the rows the test sets,
 * and the columns and codebooks are put into StaticData for the test and given back after it.
 */
class ExecuteProcessConditionTest {

	private static final UUID INVOICE = UUID.randomUUID();
	private static final UUID ITEM = UUID.randomUUID();
	private static final UUID PARTNER = UUID.randomUUID();
	/** The table of invoice items the process runs on, and the table of partners its column partner points to. */
	private static final UUID ITEMS = UUID.randomUUID();
	private static final UUID PARTNERS = UUID.randomUUID();
	private static final UUID ORDERS = UUID.randomUUID();

	private MemoryDatabase database;
	private List<ModelColumnDTO> savedColumns;
	private Map<UUID, List<ComboboxDTO>> savedCodebooks;

	@BeforeEach
	void memoryDatabase() throws ReflectiveOperationException {
		database = new MemoryDatabase();
		Field field = ExecuteProcess.class.getDeclaredField("databaseService");
		field.setAccessible(true);
		field.set(null, database);
	}

	/**
	 * partner of the items is a link to the partners, which know this partner as "Mega d.o.o."; number of another
	 * table (orders) is a link too, and must not change the number of the items.
	 */
	@BeforeEach
	void codebooks() {
		savedColumns = StaticData.modelColumns;
		savedCodebooks = StaticData.modelCodebook;
		StaticData.modelColumns = new ArrayList<>(List.of(column(ITEMS, "partner", PARTNERS),
				column(ITEMS, "amount", null), column(ORDERS, "number", PARTNERS)));
		StaticData.modelCodebook = new java.util.concurrent.ConcurrentHashMap<>(Map.of(PARTNERS,
				List.of(new ComboboxDTO(UUID.randomUUID(), "Alfa a.d."), new ComboboxDTO(PARTNER, "Mega d.o.o."))));
	}

	@AfterEach
	void giveStaticDataBack() {
		StaticData.modelColumns = savedColumns;
		StaticData.modelCodebook = savedCodebooks;
	}

	private static ModelColumnDTO column(UUID modelId, String code, UUID codebookId) {
		ModelColumnDTO column = new ModelColumnDTO();
		column.setId(UUID.randomUUID());
		column.setModelId(modelId);
		column.setCode(code);
		column.setCodebookId(codebookId);
		return column;
	}

	/** An item of an invoice as ExecuteProcess reads it: id, parent and the columns by their codes. */
	private static LinkedHashMap<String, Object> item(BigDecimal amount) {
		LinkedHashMap<String, Object> record = new LinkedHashMap<>();
		record.put("id", ITEM);
		record.put("parent", INVOICE);
		record.put("amount", amount);
		record.put("partner", PARTNER);
		record.put("number", "2026-17");
		return record;
	}

	private static Object call(String name, Class<?>[] types, Object... arguments) {
		try {
			Method method = ExecuteProcess.class.getDeclaredMethod(name, types);
			method.setAccessible(true);
			return method.invoke(null, arguments);
		} catch (InvocationTargetException e) {
			if (e.getCause() instanceof RuntimeException runtime)
				throw runtime;
			throw new IllegalStateException(e.getCause());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("ExecuteProcess." + name + " changed", e);
		}
	}

	private Boolean condition(String sql, LinkedHashMap<String, Object> record, Object... rows) {
		database.nativeRows = new ArrayList<>(Arrays.asList(rows));
		return (Boolean) call("checkItemCondition",
				new Class<?>[] { String.class, LinkedHashMap.class, java.sql.Connection.class }, sql, record, null);
	}

	/** The title of a notification: plain text, the values go in as they are. */
	private static String text(String text, LinkedHashMap<String, Object> record) {
		return fill(text, record, false);
	}

	/** The body of a notification: HTML, the values of the record go in escaped. */
	private static String body(String text, LinkedHashMap<String, Object> record) {
		return fill(text, record, true);
	}

	private static String fill(String text, LinkedHashMap<String, Object> record, boolean html) {
		return (String) call("changeObjectData",
				new Class<?>[] { LinkedHashMap.class, String.class, UUID.class, boolean.class }, record, text, ITEMS,
				html);
	}

	// entry condition

	@Test
	void theColumnsOfTheRecordAreBoundInTheOrderOfTheQuery() {
		condition("select coalesce(:amount, 0) > 10000 and not exists (select 1 from invoice where id = :parent)",
				item(new BigDecimal("12500.00")), true);

		assertFalse(database.nativeQuery.contains(":"), database.nativeQuery);
		assertEquals(Map.of(1, new BigDecimal("12500.00"), 2, INVOICE), database.nativeParameters);
	}

	@Test
	void aColumnUsedTwiceIsBoundTwiceAndTheIdIsTheRecord() {
		condition("select :id is not null and (:partner is null or exists (select 1 from partner where id = :partner))",
				item(BigDecimal.ONE), true);

		assertEquals(Map.of(1, ITEM, 2, PARTNER, 3, PARTNER), database.nativeParameters);
	}

	@Test
	void aNameThatIsNotAColumnIsBoundAsNull() {
		condition("select :approved_by is null", item(BigDecimal.ONE), true);

		assertTrue(database.nativeParameters.containsKey(1));
		assertEquals(null, database.nativeParameters.get(1));
	}

	@Test
	void trueEntersTheStep() {
		assertTrue(condition("select true", item(BigDecimal.ONE), true));
	}

	@Test
	void falseOrNoRowSkipsTheStep() {
		assertFalse(condition("select false", item(BigDecimal.ONE), false));
		assertFalse(condition("select true from invoice where false", item(BigDecimal.ONE)));
	}

	@Disabled("""
			ExecuteProcess.checkItemCondition returns the Boolean as it came, and goToNextStep unboxes it with \
			"if (!checkItemCondition(...))": a condition that gives null (a comparison with an empty field) throws a \
			NullPointerException, and the start or the decision on the task fails with no message. \
			Fix: return Boolean.TRUE.equals(checkQuery.getFirst()); then remove @Disabled and change the warning \
			"null is not an answer" in developers/processes-sql (en + sr).""")
	@Test
	void nullSkipsTheStep() {
		assertEquals(Boolean.FALSE, condition("select :amount > 100000", item(null), (Object) null));
	}

	// fields in a notification

	@Test
	void aColumnBetweenHashesIsReplacedByItsValue() {
		assertEquals("Invoice item 2026-17, amount 12500.00", text("Invoice item #number#, amount #amount#",
				item(new BigDecimal("12500.00"))));
	}

	@Test
	void aLinkToACodebookGivesTheDescriptionOfTheChosenRowAndTheParentStaysTheInvoice() {
		assertEquals("Mega d.o.o. / " + INVOICE, text("#partner# / #parent#", item(BigDecimal.ONE)));
	}

	@Test
	void aLinkThatCameAsTextIsFoundAsWell() {
		LinkedHashMap<String, Object> record = item(BigDecimal.ONE);
		record.put("partner", PARTNER.toString());

		assertEquals("Mega d.o.o.", text("#partner#", record));
	}

	@Test
	void aRowTheCodebookDoesNotKnowGivesItsId() {
		UUID unknown = UUID.randomUUID();
		LinkedHashMap<String, Object> record = item(BigDecimal.ONE);
		record.put("partner", unknown);

		assertEquals(unknown.toString(), text("#partner#", record));
	}

	@Test
	void anEmptyLinkGivesNothing() {
		LinkedHashMap<String, Object> record = item(BigDecimal.ONE);
		record.put("partner", null);

		assertEquals("[]", text("[#partner#]", record));
	}

	@Test
	void aLinkOfAnotherTableDoesNotChangeAFieldWithTheSameCode() {
		assertEquals("2026-17", text("#number#", item(BigDecimal.ONE)));
	}

	@Disabled("""
			ExecuteProcess.changeObjectData calls StaticData.modelCodebook.get(column.getCodebookId()).stream(): when \
			the codebook has no list in StaticData (it did not load, or the codebook table was deleted while a column \
			still points to it) that is a NullPointerException, and the step of the notification ends in ERROR. \
			Fix: StaticData.modelCodebook.getOrDefault(column.getCodebookId(), List.of()); then remove @Disabled.""")
	@Test
	void aCodebookThatIsNotLoadedGivesTheId() {
		StaticData.modelCodebook.remove(PARTNERS);

		assertEquals(PARTNER.toString(), text("#partner#", item(BigDecimal.ONE)));
	}

	@Test
	void anEmptyFieldGivesNothingAndTheSameFieldCanStandTwice() {
		assertEquals("[] [] 2026-17", text("[#amount#] [#amount#] #number#", item(null)));
	}

	@Test
	void aNameThatIsNotAColumnStaysAsWritten() {
		assertEquals("#total# and #number", text("#total# and #number", item(BigDecimal.ONE)));
	}

	@Test
	void aColumnWhoseCodeStartsLikeAnotherIsNotMixedUp() {
		LinkedHashMap<String, Object> record = item(BigDecimal.ONE);
		record.put("number_external", "EXT-9");

		assertEquals("2026-17 EXT-9", text("#number# #number_external#", record));
	}

	// the body is HTML

	@Test
	void aValueInTheBodyShowsAsWrittenAndIsNotReadAsHtml() {
		LinkedHashMap<String, Object> record = item(BigDecimal.ONE);
		record.put("number", "<a href=\"https://example.com\">R&D</a> 'x'");

		assertEquals("<p>Item &lt;a href=&quot;https://example.com&quot;&gt;R&amp;D&lt;/a&gt; &#39;x&#39;</p>",
				body("<p>Item #number#</p>", record));
	}

	@Test
	void theSameValueInTheTitleStaysAsItIs() {
		LinkedHashMap<String, Object> record = item(BigDecimal.ONE);
		record.put("number", "R&D <1>");

		assertEquals("Item R&D <1>", text("Item #number#", record));
	}

	@Test
	void theHtmlOfTheBodyAroundTheFieldsIsKept() {
		assertEquals("<p><b>2026-17</b> &amp; <i>12500.00</i></p>",
				body("<p><b>#number#</b> &amp; <i>#amount#</i></p>", item(new BigDecimal("12500.00"))));
	}

	@Test
	void aNewLineOfAValueBecomesALineBreakInTheBody() {
		LinkedHashMap<String, Object> record = item(BigDecimal.ONE);
		record.put("number", "first\r\nsecond");

		assertEquals("first<br>second", body("#number#", record));
	}

	@Test
	void theDescriptionFromTheCodebookIsEscapedInTheBody() {
		StaticData.modelCodebook.put(PARTNERS, List.of(new ComboboxDTO(PARTNER, "Smith & Sons")));

		assertEquals("Smith &amp; Sons", body("#partner#", item(BigDecimal.ONE)));
		assertEquals("Smith & Sons", text("#partner#", item(BigDecimal.ONE)));
	}

	@Test
	void anEmptyFieldGivesNothingInTheBodyToo() {
		assertEquals("<p></p>", body("<p>#amount#</p>", item(null)));
	}

	@Test
	void theTextWithoutFieldsIsLeftAlone() {
		assertEquals("Approve the invoice", text("Approve the invoice", item(BigDecimal.ONE)));
	}
}
