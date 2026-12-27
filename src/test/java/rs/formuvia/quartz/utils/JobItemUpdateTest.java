package rs.formuvia.quartz.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.quartz.Scheduler;

import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.NotNullException;
import rs.formuvia.quartz.dto.JobItemDTO;
import rs.formuvia.quartz.entity.JobCron;
import rs.formuvia.quartz.entity.JobItem;
import rs.formuvia.quartz.enums.JobExportType;
import rs.formuvia.quartz.enums.JobOutputType;
import rs.formuvia.quartz.enums.JobType;
import rs.formuvia.report.entity.Report;
import rs.formuvia.report.enums.ReportType;
import rs.formuvia.utils.StaticData;

/**
 * What JobItemUpdate keeps and refuses when a job of a report is saved: which
 * job goes with which kind of report, the kind of file (CSV/Excel only for SQL;
 * Jasper and JSON make their own file), the kind of mail output, and the
 * schedule (jobCronId is never taken from the request). The database is a proxy
 * that answers the few calls the class makes and keeps what is saved in memory;
 * no scheduler runs (StaticData.databaseScheduler is null, or a proxy that writes
 * down what it is asked).
 */
class JobItemUpdateTest {

	@BeforeAll
	static void fieldsOfTheDto() {
		// what the application caches on start (AppStartUpImpl); a missing field is
		// named through it
		StaticData.classFields.put(JobItemDTO.class,
				Arrays.stream(JobItemDTO.class.getDeclaredFields()).peek(a -> a.setAccessible(true)).toList());
	}

	private final List<Object> rows = new ArrayList<>();

	private final DatabaseService database = (DatabaseService) Proxy.newProxyInstance(
			DatabaseService.class.getClassLoader(), new Class<?>[] { DatabaseService.class },
			(_, method, args) -> switch (method.getName()) {
			case "exists" -> false;
			case "findById" -> rows.stream().filter(((Class<?>) args[1])::isInstance)
					.filter(a -> Objects.equals(id(a), args[0])).findFirst().orElse(null);
			case "save" -> {
				if (id(args[0]) == null)
					setId(args[0], UUID.randomUUID());
				if (rows.stream().noneMatch(a -> a == args[0]))
					rows.add(args[0]);
				yield args[0];
			}
			default -> throw new UnsupportedOperationException(method.getName());
			});

	private static Object id(Object row) {
		try {
			Field field = row.getClass().getDeclaredField("id");
			field.setAccessible(true);
			return field.get(row);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void setId(Object row, UUID id) {
		try {
			Field field = row.getClass().getDeclaredField("id");
			field.setAccessible(true);
			field.set(row, id);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private Report report(ReportType type) {
		Report report = new Report();
		report.setId(UUID.randomUUID());
		report.setType(type);
		report.setName("Invoices");
		rows.add(report);
		return report;
	}

	/**
	 * A job that runs every minute; the parts of the schedule are not what these
	 * tests look at.
	 */
	private static JobItemDTO job(Report report, JobType type) {
		JobItemDTO job = new JobItemDTO();
		job.setName("Invoices of the day");
		job.setJobType(type);
		job.setReportId(report.getId());
		job.setActive(false);
		job.setConditional(false);
		job.setJobCronAnyMinutes(true);
		job.setJobCronAnyHours(true);
		job.setJobCronAnyDay(true);
		job.setJobCronAnyMonth(true);
		job.setJobCronAnyDOfWeek(true);
		job.setJobCronAnyYear(true);
		return job;
	}

	private static JobItemDTO mail(Report report, JobOutputType output) {
		JobItemDTO job = job(report, JobType.SEND_MAIL);
		job.setJobOutputType(output);
		job.setReceive("ana@example.com");
		job.setMailSubject("Invoices");
		job.setSmtpId(UUID.randomUUID());
		job.setFileName("invoices");
		return job;
	}

	private static JobItemDTO rabbit(Report report) {
		JobItemDTO job = job(report, JobType.RABBITMQ_SEND);
		job.setRabbitServerId(UUID.randomUUID());
		job.setRabbitExchange("accounting");
		job.setRabbitRoute("invoice.created");
		return job;
	}

	private static JobItemDTO exportFile(Report report) {
		JobItemDTO job = job(report, JobType.EXPORT_FILE);
		job.setFilePath("/srv/export");
		job.setFileName("invoices");
		return job;
	}

	private JobItemDTO save(JobItemDTO job) throws Exception {
		JobItemUpdate update = new JobItemUpdate(job, true, false);
		Field field = JobItemUpdate.class.getDeclaredField("databaseService");
		field.setAccessible(true);
		field.set(update, database);
		return update.execute(null);
	}

	/** The key of the message the user gets, or the field that is missing. */
	private String refusal(JobItemDTO job) {
		Exception thrown = assertThrows(Exception.class, () -> save(job));
		if (thrown instanceof CommonException common)
			return common.getInMessage();
		if (thrown instanceof NotNullException notNull)
			return notNull.getField().getName();
		fail("refused without a message for the user: " + thrown);
		return null;
	}

	private final List<String> scheduled = new ArrayList<>();
	private final Scheduler schedulerBefore = StaticData.databaseScheduler;

	private void startScheduler() {
		StaticData.databaseScheduler = (Scheduler) Proxy.newProxyInstance(Scheduler.class.getClassLoader(),
				new Class<?>[] { Scheduler.class }, (_, method, _) -> {
					scheduled.add(method.getName());
					return method.getName().equals("checkExists") ? (Object) false : null;
				});
	}

	@AfterEach
	void restoreScheduler() {
		StaticData.databaseScheduler = schedulerBefore;
	}

	/** 30 February, every year. */
	private JobItemDTO impossible() {
		JobItemDTO job = exportFile(report(ReportType.JSON));
		job.setActive(true);
		job.setJobCronAnyDay(false);
		job.setJobCronInDay("30");
		job.setJobCronAnyMonth(false);
		job.setJobCronInMonth("2");
		return job;
	}

	@Test
	void aJobThatWouldNeverRunIsRefusedBeforeTheScheduleIsTouched() {
		startScheduler();
		assertEquals("jobNeverRuns", refusal(impossible()));

		JobItemDTO past = exportFile(report(ReportType.JSON));
		past.setActive(true);
		past.setJobCronAnyYear(false);
		past.setJobCronInYear("2020");
		assertEquals("jobNeverRuns", refusal(past));
		assertEquals(List.of(), scheduled, "a job left in the schedule could be neither opened nor deleted");
	}

	@Test
	void aJobThatIsOffMayHaveADateThatHasPassed() throws Exception {
		startScheduler();
		JobItemDTO job = impossible();
		job.setActive(false);
		save(job);
		assertEquals(List.of("addJob", "checkExists"), scheduled);
	}

	@Test
	void aJobWithAGoodScheduleGoesIntoIt() throws Exception {
		startScheduler();
		JobItemDTO job = exportFile(report(ReportType.JSON));
		job.setActive(true);
		save(job);
		assertEquals(List.of("addJob", "checkExists", "scheduleJob"), scheduled);
	}

	@Test
	void atTheStartOfTheApplicationAnOldJobIsNoReasonToStop() {
		startScheduler();
		JobItemDTO job = impossible();
		job.setId(UUID.randomUUID());
		JobItemUpdate.loadJob(job, false);
		assertEquals("addJob", scheduled.getFirst(), "it stays in the list of jobs");
	}

	@Test
	void anSqlReportGoesAlongAMailAsExcel() throws Exception {
		JobItemDTO job = mail(report(ReportType.SQL), JobOutputType.ATTACHMENT);
		job.setExportType(JobExportType.EXCEL);

		assertEquals(JobExportType.EXCEL, save(job).getExportType());
	}

	@Test
	void anSqlReportWrittenToAFileKeepsTheKindAndTheSeparator() throws Exception {
		JobItemDTO job = exportFile(report(ReportType.SQL));
		job.setExportType(JobExportType.CSV);
		job.setCsvDelimiter(";");

		JobItemDTO saved = save(job);
		assertEquals(JobExportType.CSV, saved.getExportType());
		assertEquals(";", saved.getCsvDelimiter());
	}

	@Test
	void anSqlReportAsAnAttachmentNeedsTheKindOfFile() {
		assertEquals("exportType", refusal(mail(report(ReportType.SQL), JobOutputType.ATTACHMENT)));
	}

	@Test
	void aJsonReportMakesItsOwnFileSoAKindOfFileSentAlongIsDropped() throws Exception {
		// a CSV left over in the request must neither be kept nor ask for a separator
		JobItemDTO job = mail(report(ReportType.JSON), JobOutputType.ATTACHMENT);
		job.setExportType(JobExportType.CSV);

		JobItemDTO saved = save(job);
		assertNull(saved.getExportType());
		assertNull(saved.getCsvDelimiter());
		assertEquals("invoices", saved.getFileName());
	}

	@Test
	void aJsonReportCanStandInTheMailAndBeWrittenToAFile() throws Exception {
		JobItemDTO inline = save(mail(report(ReportType.JSON), JobOutputType.INLINE));
		assertEquals(JobOutputType.INLINE, inline.getJobOutputType());
		assertNull(inline.getFileName());

		JobItemDTO job = exportFile(report(ReportType.JSON));
		job.setName("Invoices to a file");
		job.setExportType(JobExportType.EXCEL);
		JobItemDTO file = save(job);
		assertEquals("/srv/export", file.getFilePath());
		assertNull(file.getExportType());
	}

	@Test
	void onlyAnSqlReportCanBeConditional() throws Exception {
		JobItemDTO job = exportFile(report(ReportType.JSON));
		job.setConditional(true);
		assertFalse(save(job).getConditional());
	}

	@Test
	void aReportThatReadsIsNotRunAsAnExecuteJob() {
		assertEquals("wrongType", refusal(job(report(ReportType.JSON), JobType.EXECUTE)));
		assertEquals("wrongType", refusal(job(report(ReportType.EXECUTE), JobType.SEND_MAIL)));
	}

	@Test
	void aJasperReportWrittenToAFileNeedsNoKindOfMailOutput() throws Exception {
		JobItemDTO saved = save(exportFile(report(ReportType.JASPER)));
		assertNull(saved.getJobOutputType());
		assertNull(saved.getExportType());
	}

	@Test
	void aJasperReportCannotStandInTheMail() {
		assertEquals("wrongOutputType", refusal(mail(report(ReportType.JASPER), JobOutputType.INLINE)));
	}

	@Test
	void aChangedJobKeepsItsOwnScheduleWhateverScheduleIdIsSent() throws Exception {
		Report report = report(ReportType.SQL);
		JobCron own = new JobCron();
		own.setId(UUID.randomUUID());
		JobItem stored = new JobItem();
		stored.setId(UUID.randomUUID());
		stored.setName("Invoices of the day");
		stored.setJobCron(own);
		rows.add(own);
		rows.add(stored);
		UUID ownId = own.getId();
		UUID otherJobsSchedule = UUID.randomUUID();

		JobItemDTO job = mail(report, JobOutputType.INLINE);
		job.setId(stored.getId());
		job.setJobCronId(otherJobsSchedule);

		assertEquals(ownId, save(job).getJobCronId());
	}

	@Test
	void aNewJobGetsANewScheduleWhateverScheduleIdIsSent() throws Exception {
		UUID otherJobsSchedule = UUID.randomUUID();
		JobItemDTO job = mail(report(ReportType.SQL), JobOutputType.INLINE);
		job.setJobCronId(otherJobsSchedule);

		assertNotEquals(otherJobsSchedule, save(job).getJobCronId());
	}

	@Test
	void onlyAJsonReportIsSentToRabbitMq() {
		assertEquals("onlyJsonInRabbitJob", refusal(rabbit(report(ReportType.SQL))));
		assertEquals("onlyJsonInRabbitJob", refusal(rabbit(report(ReportType.JASPER))));
		assertEquals("wrongType", refusal(rabbit(report(ReportType.EXECUTE))));
	}

	@Test
	void aRabbitMqJobNeedsTheServerTheExchangeAndTheRoutingKey() {
		JobItemDTO noServer = rabbit(report(ReportType.JSON));
		noServer.setRabbitServerId(null);
		assertEquals("rabbitServerId", refusal(noServer));

		JobItemDTO noExchange = rabbit(report(ReportType.JSON));
		noExchange.setRabbitExchange(" ");
		assertEquals("rabbitExchange", refusal(noExchange));

		JobItemDTO noRoute = rabbit(report(ReportType.JSON));
		noRoute.setRabbitRoute(null);
		assertEquals("rabbitRoute", refusal(noRoute));
	}

	@Test
	void aRabbitMqJobKeepsNothingOfAMailOrAFile() throws Exception {
		// what is left in the request when the user switches the kind of job in the form
		JobItemDTO job = rabbit(report(ReportType.JSON));
		job.setJobOutputType(JobOutputType.ATTACHMENT);
		job.setReceive("ana@example.com");
		job.setMailSubject("Invoices");
		job.setMailBody("Hello");
		job.setFileName("invoices.json");
		job.setFilePath("/srv/export");
		job.setExportType(JobExportType.CSV);
		job.setCsvDelimiter(";");
		job.setRabbitReplyTo("accounting.reply");
		job.setRabbitType("invoice.daily");

		JobItemDTO saved = save(job);
		assertEquals("accounting", saved.getRabbitExchange());
		assertEquals("invoice.created", saved.getRabbitRoute());
		assertEquals("accounting.reply", saved.getRabbitReplyTo());
		assertEquals("invoice.daily", saved.getRabbitType());
		assertNull(saved.getJobOutputType());
		assertNull(saved.getReceive());
		assertNull(saved.getMailSubject());
		assertNull(saved.getMailBody());
		assertNull(saved.getFileName());
		assertNull(saved.getFilePath());
		assertNull(saved.getExportType());
		assertNull(saved.getCsvDelimiter());
	}

	@Test
	void anotherJobOfAReportKeepsNothingOfRabbitMq() throws Exception {
		JobItemDTO job = mail(report(ReportType.JSON), JobOutputType.INLINE);
		job.setRabbitServerId(UUID.randomUUID());
		job.setRabbitExchange("accounting");
		job.setRabbitRoute("invoice.created");
		job.setRabbitReplyTo("accounting.reply");
		job.setRabbitType("invoice.daily");

		JobItemDTO saved = save(job);
		assertNull(saved.getRabbitServerId());
		assertNull(saved.getRabbitExchange());
		assertNull(saved.getRabbitRoute());
		assertNull(saved.getRabbitReplyTo());
		assertNull(saved.getRabbitType());
	}
}
