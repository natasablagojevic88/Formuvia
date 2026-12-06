package rs.formuvia.report.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import jakarta.ws.rs.WebApplicationException;
import rs.formuvia.report.service.impl.ReportPreviewServiceImpl;

/**
 * The SQL of a report names its parameters as ":code". ReportServiceImpl checks with ParameterTablesNamesFinder
 * that a parameter is really used in the query, and ReportPreviewServiceImpl turns ":code" into "?" with
 * QuestionMarkDeParser (getQueryPart), keeping the order in which the values are bound. The entry condition of a
 * process step goes through the same getQueryPart. Both depend on JSqlParser and are the
 * first to break when its version is raised.
 */
class ReportQueryParserTest {

	private static Set<String> parameterNames(String sql) throws JSQLParserException {
		Statement statement = CCJSqlParserUtil.parse(sql);
		ParameterTablesNamesFinder finder = new ParameterTablesNamesFinder();
		finder.getTables(statement);
		return finder.getNames();
	}

	/** The SQL with "?" in place of each parameter, and the names in the order their values are bound. */
	private static Object[] questionMarks(String sql) {
		return ReportPreviewServiceImpl.getQueryPart(sql);
	}

	@Test
	void findsParametersInWhere() throws JSQLParserException {
		assertEquals(Set.of("dateFrom", "dateTo", "status"), parameterNames(
				"select * from invoice where issued between :dateFrom and :dateTo and status = :status"));
	}

	@Test
	void findsParametersInSubqueriesJoinsAndFunctions() throws JSQLParserException {
		assertEquals(Set.of("customer", "year", "limit_amount"), parameterNames("""
				select i.number, c.name
				from invoice i
				join customer c on c.id = i.customer_id and c.code = :customer
				where extract(year from i.day) = :year
				  and i.id in (select invoice_id from item where amount > :limit_amount)"""));
	}

	@Test
	void findsParametersOfAProcedureCall() throws JSQLParserException {
		// an EXECUTE report runs a procedure; its parameters are in the argument list
		assertEquals(Set.of("from_day", "to_day"), parameterNames("call close_month(:from_day, :to_day)"));
	}

	@Test
	void aQueryWithoutParametersHasNone() throws JSQLParserException {
		assertEquals(Set.of(), parameterNames("select count(*) from invoice"));
	}

	@Test
	void namedParametersBecomeQuestionMarksInTheirOrder() {
		Object[] part = questionMarks("select * from invoice where issued >= :from and issued <= :to and status = :status");

		assertEquals("SELECT * FROM invoice WHERE issued >= ? AND issued <= ? AND status = ?", part[0]);
		assertEquals(List.of("from", "to", "status"), part[1]);
	}

	@Test
	void aParameterUsedTwiceIsBoundTwice() {
		Object[] part = questionMarks("select * from invoice where :day between valid_from and valid_to or issued = :day");

		assertEquals(List.of("day", "day"), part[1]);
	}

	@Test
	void textThatLooksLikeAParameterInsideQuotesStaysAsItIs() {
		Object[] part = questionMarks("select ':not_a_parameter' as label from invoice where id = :id");

		assertEquals(List.of("id"), part[1]);
		assertEquals("SELECT ':not_a_parameter' AS label FROM invoice WHERE id = ?", part[0]);
	}

	@Test
	void invalidSqlIsRefused() {
		// ReportServiceImpl answers this with "invalidQuery"
		assertThrows(JSQLParserException.class, () -> parameterNames("select from where"));
	}

	@Test
	void anOptionalParameterWithACastIsBoundEachTime() {
		Object[] part = questionMarks("""
				select * from invoice
				where (cast(:from as date) is null or issued >= :from)
				  and (cast(:partner as uuid) is null or partner = cast(:partner as uuid))""");

		assertEquals(List.of("from", "from", "partner", "partner"), part[1]);
	}

	@Test
	void anOrderChosenByTheUserIsBoundInsideCase() {
		// developers/report-sql, "Order chosen by the user": a parameter is a value, so the order goes through CASE
		Object[] part = questionMarks("""
				select i.number, i.issued, i.amount
				from invoice i
				order by
				  case when :sort = 'issued' then i.issued end desc,
				  case when :sort = 'amount' then i.amount end desc,
				  i.number""");

		assertEquals(List.of("sort", "sort"), part[1]);
		assertEquals(false, part[0].toString().contains(":sort"));
	}

	@Test
	void aParameterInOrderByIsAValueNotAColumn() {
		// "order by :sort" is valid SQL and sorts every row by the same value
		Object[] part = questionMarks("select code, amount from invoice order by :sort");

		assertEquals("SELECT code, amount FROM invoice ORDER BY ?", part[0]);
		assertEquals(List.of("sort"), part[1]);
	}

	@Test
	void anEntryConditionIsBoundFromTheColumnsOfTheRecord() {
		// ExecuteProcess.checkItemCondition binds each name from the record, :id and :parent included
		Object[] part = questionMarks(
				"select coalesce(:amount, 0) > 10000 and not exists (select 1 from invoice where id = :parent and paid)");

		assertEquals(List.of("amount", "parent"), part[1]);
	}

	@Test
	void theParametersOfAProcedureCallAreBound() {
		Object[] part = questionMarks("call invoice_close_month(cast(:month as date), :partner)");

		assertEquals(List.of("month", "partner"), part[1]);
		assertEquals(false, part[0].toString().contains(":"), part[0].toString());
	}

	@Test
	void theParametersOfAnUpdateAreBound() {
		Object[] part = questionMarks("update invoice set status = :status where due_date < :day and not paid");

		assertEquals(List.of("status", "day"), part[1]);
		assertEquals(false, part[0].toString().contains(":"), part[0].toString());
	}

	@Test
	void theParametersOfAnInsertAndADeleteAreBound() {
		assertEquals(List.of("text", "day"),
				questionMarks("insert into log_entry (text, day) values (:text, :day)")[1]);
		assertEquals(List.of("day"), questionMarks("delete from log_entry where day < :day")[1]);
	}

	@Test
	void aFunctionInTheSelectListHasItsParametersReplaced() {
		Object[] part = questionMarks("select additional.create_json_report(:from_number, :to_number)");

		assertEquals("SELECT additional.create_json_report(?, ?)", part[0]);
		assertEquals(List.of("from_number", "to_number"), part[1]);
	}

	@Test
	void aParameterOfAFunctionInFromIsFound() throws JSQLParserException {
		assertEquals(Set.of("from_number", "to_number"),
				parameterNames("select * from additional.create_json_report(:from_number, :to_number)"));
	}

	@Disabled("""
			SelectDeParser writes a function in FROM (a TableFunction) as plain text, past QuestionMarkDeParser, so \
			"select * from f(:a, :b)" goes to the database with :a and :b still in it and nothing is bound. \
			Fix: a QuestionMarkSelectDeParser that overrides visit(TableFunction, context) and sends the function \
			through getExpressionVisitor(), used in getQueryPart instead of SelectDeParser; then remove @Disabled.""")
	@Test
	void aFunctionInFromHasItsParametersReplaced() {
		Object[] part = questionMarks("select * from additional.create_json_report(:from_number, :to_number) as r");
		assertEquals("SELECT * FROM additional.create_json_report(?, ?) AS r", part[0]);
		assertEquals(List.of("from_number", "to_number"), part[1]);

		part = questionMarks("select r.* from a join lateral f(a.id, :p) r on true where r.x > :min");
		assertEquals("SELECT r.* FROM a JOIN LATERAL f(a.id, ?) r ON true WHERE r.x > ?", part[0]);
		assertEquals(List.of("p", "min"), part[1]);
	}

	@Test
	void invalidSqlIsRefusedByGetQueryPart() {
		assertThrows(WebApplicationException.class, () -> questionMarks("select from where"));
	}

	@Test
	void aColumnNamedLikeAnSqlWordMustCarryItsTable() {
		// JSqlParser takes a bare "number" for a word of SQL, PostgreSQL does not; a column code may be "number".
		// With the table in front, or in quotes, it is read as a column. The guide (developers/database) says so.
		assertThrows(WebApplicationException.class, () -> questionMarks("select number from invoice"));
		assertEquals("SELECT i.number FROM invoice i", questionMarks("select i.number from invoice i")[0]);
		assertEquals(List.of("number"), questionMarks("select i.amount from invoice i where i.number = :number")[1]);
	}
}
