package rs.formuvia.model.utils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import rs.formuvia.exceptions.CommonException;

/**
 * The queries a column (and a report parameter, and the entry condition of a process step) may carry:
 * UpdateColumnModel.checkDefaultValue for one value, checkListOfValuesQuery for a list of a value and its text. The
 * user guide (developers/form-sql, "Rules for both queries") promises exactly these rules.
 */
class UpdateColumnModelSqlTest {

	private static void refused(String key, Executable check) {
		CommonException exception = assertThrows(CommonException.class, check);
		assertEquals(key, exception.getInMessage());
	}

	private static void defaultRefused(String key, String query) {
		refused(key, () -> UpdateColumnModel.checkDefaultValue(query));
	}

	private static void listRefused(String key, String query) {
		refused(key, () -> UpdateColumnModel.checkListOfValuesQuery(query));
	}

	// default value

	@Test
	void aDefaultValueIsOneColumn() {
		assertDoesNotThrow(() -> UpdateColumnModel.checkDefaultValue("select current_date"));
		assertDoesNotThrow(() -> UpdateColumnModel.checkDefaultValue("""
				select partner from invoice
				group by partner
				order by count(*) desc
				limit 1"""));
	}

	@Test
	void anEntryConditionPassesTheSameCheck() {
		// UpdateBpmModel checks the SQL condition of a step with checkDefaultValue, parameters included
		assertDoesNotThrow(() -> UpdateColumnModel.checkDefaultValue("select coalesce(:amount, 0) > 100000"));
		assertDoesNotThrow(() -> UpdateColumnModel
				.checkDefaultValue("select exists (select 1 from partner where id = :partner and code like 'GOV%')"));
	}

	@Test
	void aDefaultValueWithTwoColumnsIsRefused() {
		defaultRefused("selectMustHave1Column", "select id, name from partner");
	}

	@Test
	void everyPartOfAUnionMustHaveOneColumn() {
		assertDoesNotThrow(() -> UpdateColumnModel.checkDefaultValue("select 1 union all select 2"));
		defaultRefused("selectMustHave1Column", "select 1 union all select 2, 3");
	}

	@Test
	void selectStarIsRefused() {
		defaultRefused("selectStarNotAllowed", "select * from invoice");
	}

	@Test
	void onlyASelectIsAllowed() {
		defaultRefused("onlySelectAllowed", "update invoice set paid = true");
		defaultRefused("onlySelectAllowed", "delete from invoice");
		defaultRefused("onlySelectAllowed", "call invoice_recalculate(null)");
	}

	@Test
	void textThatIsNotSqlIsRefused() {
		defaultRefused("invalidQuery", "select from where");
	}

	// list of values

	@Test
	void aListOfValuesIsAValueAndItsText() {
		assertDoesNotThrow(() -> UpdateColumnModel.checkListOfValuesQuery("select id, name from partner order by name"));
	}

	@Test
	void aFixedListIsAUnionOfPairs() {
		assertDoesNotThrow(() -> UpdateColumnModel.checkListOfValuesQuery("""
				select 'DRAFT', 'invoiceStatus.DRAFT'
				union all select 'SENT', 'invoiceStatus.SENT'
				union all select 'PAID', 'invoiceStatus.PAID'"""));
	}

	@Test
	void aListWithOneOrThreeColumnsIsRefused() {
		listRefused("selectMustHave2Column", "select name from partner");
		listRefused("selectMustHave2Column", "select id, code, name from partner");
		listRefused("selectMustHave2Column", "select 'A', 'a' union all select 'B'");
	}

	@Test
	void aListWithSelectStarIsRefused() {
		listRefused("selectStarNotAllowed", "select * from partner");
	}

	@Test
	void aListMustBeASelect() {
		listRefused("onlySelectAllowed", "insert into partner (name) values ('x')");
		listRefused("invalidQuery", "select id, from partner");
	}
}
