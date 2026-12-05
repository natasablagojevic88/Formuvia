package rs.formuvia.report.utils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;

import rs.formuvia.exceptions.CommonException;
import rs.formuvia.report.enums.ReportType;

/**
 * What the SQL of a report may hold before it is saved (UpdateReport.checkSqlQuery): a SQL report is one SELECT, an
 * EXECUTE report one CALL, UPDATE, INSERT or DELETE. The user guide (developers/report-sql) describes the same.
 */
class UpdateReportSqlTest {

	private static void check(ReportType type, String sql) throws Throwable {
		Method method = UpdateReport.class.getDeclaredMethod("checkSqlQuery", ReportType.class, String.class);
		method.setAccessible(true);
		try {
			method.invoke(new UpdateReport(null, null), type, sql);
		} catch (InvocationTargetException e) {
			throw e.getCause();
		}
	}

	private static void refused(String key, ReportType type, String sql) {
		CommonException exception = assertThrows(CommonException.class, () -> check(type, sql), sql);
		assertEquals(key, exception.getInMessage());
	}

	@Test
	void aSqlReportIsOneSelectAndMayUseStar() {
		assertDoesNotThrow(() -> check(ReportType.SQL, "select * from invoice where issued >= :from"));
		assertDoesNotThrow(() -> check(ReportType.SQL, """
				select p.name as "Partner", sum(i.amount) as "Turnover"
				from invoice i
				join partner p on p.id = i.partner
				group by p.name
				order by 2 desc"""));
		assertDoesNotThrow(() -> check(ReportType.SQL, "select 1;"));
	}

	@Test
	void aSqlReportThatChangesDataIsRefused() {
		refused("onlySelectAllowed", ReportType.SQL, "update invoice set paid = true");
		refused("onlySelectAllowed", ReportType.SQL, "call invoice_close_month(:month)");
	}

	@Test
	void anExecuteReportIsACallOrAChange() {
		assertDoesNotThrow(() -> check(ReportType.EXECUTE, "call invoice_close_month(cast(:month as date))"));
		assertDoesNotThrow(() -> check(ReportType.EXECUTE,
				"update invoice set status = 'OVERDUE' where not paid and due_date < current_date"));
		assertDoesNotThrow(() -> check(ReportType.EXECUTE, "insert into log_entry (text) values (:text)"));
		assertDoesNotThrow(() -> check(ReportType.EXECUTE, "delete from log_entry where day < :day"));
	}

	@Test
	void anExecuteReportThatOnlyReadsIsRefused() {
		refused("onlyExecuteAllowed", ReportType.EXECUTE, "select * from invoice");
	}

	@Test
	void twoStatementsAreRefused() {
		refused("onlyOneQueryAllowed", ReportType.SQL, "select 1; select 2");
		refused("onlyOneQueryAllowed", ReportType.EXECUTE, "update invoice set paid = true; delete from invoice");
	}

	@Test
	void textThatIsNotSqlIsRefused() {
		refused("invalidQuery", ReportType.SQL, "select from where");
	}

	@Test
	void aJasperReportHasNoSqlToCheck() {
		assertDoesNotThrow(() -> check(ReportType.JASPER, null));
		assertDoesNotThrow(() -> check(ReportType.SQL, " "));
	}
}
