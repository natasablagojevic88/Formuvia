package rs.formuvia.report.utils;

import java.io.File;
import java.net.HttpURLConnection;
import java.sql.Connection;
import java.util.Arrays;

import org.modelmapper.ModelMapper;

import jakarta.ws.rs.WebApplicationException;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.util.JRLoader;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import rs.formuvia.database.enums.ColumnType;
import rs.formuvia.database.enums.SearchOperation;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.UniqueException;
import rs.formuvia.model.utils.DownloadModelFile;
import rs.formuvia.model.utils.UpdateColumnModel;
import rs.formuvia.report.dto.ReportParameterDTO;
import rs.formuvia.report.entity.Report;
import rs.formuvia.report.entity.ReportParameter;
import rs.formuvia.report.enums.ReportType;
import rs.formuvia.utils.StringUtils;

public class UpdateReportParameter implements ExecuteQuery<ReportParameterDTO> {

	private final ReportParameterDTO reportParameterDTO;

	private DatabaseService databaseService = new DatabaseServiceImpl();
	private ModelMapper modelMapper = new ModelMapper();

	public UpdateReportParameter(ReportParameterDTO reportParameterDTO) {
		this.reportParameterDTO = reportParameterDTO;
	}

	@Override
	public ReportParameterDTO execute(Connection connection) throws Exception {
		ReportParameter reportParameter = StringUtils.isNull(reportParameterDTO.getId()) ? new ReportParameter()
				: this.databaseService.findById(reportParameterDTO.getId(), ReportParameter.class, connection);
		Report report = this.databaseService.findById(reportParameterDTO.getReportId(), Report.class, connection);

		if (report.getType().equals(ReportType.EXECUTE) || report.getType().equals(ReportType.SQL)
				|| report.getType().equals(ReportType.JSON)) {
			if (!UpdateColumnModel.COLUMN_NAME.matcher(reportParameterDTO.getCode()).matches())
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "invalidParameterCode",
						reportParameterDTO.getCode());
			Statement statement;
			try {
				statement = CCJSqlParserUtil.parse(report.getSqlQuery());
			} catch (JSQLParserException e) {
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "invalidQuery", report.getSqlQuery());
			}

			ParameterTablesNamesFinder parameterTablesNamesFinder = new ParameterTablesNamesFinder();
			parameterTablesNamesFinder.getTables(statement);
			if (!parameterTablesNamesFinder.getNames().contains(reportParameterDTO.getCode()))
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noParameterFoundInQuery",
						":" + reportParameterDTO.getCode());
		} else {
			JasperReport jasperReport = null;
			try {
				File file = DownloadModelFile.createFileFromPath(report.getJasperFile().getPath(), report.getId());
				jasperReport = ((JasperReport) JRLoader.loadObject(file));
			} catch (Exception ex) {
				throw new WebApplicationException(ex);
			}

			if (Arrays.asList(jasperReport.getParameters()).stream().filter(a -> !a.isSystemDefined())
					.filter(a -> a.getName().equals(reportParameterDTO.getCode())).count() == 0)
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noParameterFoundInJasper",
						":" + reportParameterDTO.getCode());
		}

		if (reportParameterDTO.getColumnType().equals(ColumnType.FILE)
				|| reportParameterDTO.getColumnType().equals(ColumnType.UUID))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noColumnTypeAllowed", null);

		DatabaseParameter uniqueParameter = DatabaseParameter.singleFilter(
				new DatabaseFilter[] { DatabaseFilter.valueOf("reportId", reportParameterDTO.getReportId().toString()),
						DatabaseFilter.valueOf("code", reportParameterDTO.getCode()) });

		if (StringUtils.notNull(reportParameterDTO.getId()))
			uniqueParameter.getFilters().add(
					DatabaseFilter.valueOf("id", SearchOperation.NOT_EQUALS, reportParameterDTO.getId().toString()));

		if (this.databaseService.exists(uniqueParameter, ReportParameterDTO.class, connection))
			throw new UniqueException(UniqueException.findFieldFromList(ReportParameterDTO.class, "code"),
					reportParameterDTO.getCode());

		uniqueParameter = DatabaseParameter.singleFilter(
				new DatabaseFilter[] { DatabaseFilter.valueOf("reportId", reportParameterDTO.getReportId().toString()),
						DatabaseFilter.valueOf("orderNumber", String.valueOf(reportParameterDTO.getOrderNumber())) });

		if (StringUtils.notNull(reportParameterDTO.getId()))
			uniqueParameter.getFilters().add(
					DatabaseFilter.valueOf("id", SearchOperation.NOT_EQUALS, reportParameterDTO.getId().toString()));

		if (this.databaseService.exists(uniqueParameter, ReportParameterDTO.class, connection))
			throw new UniqueException(UniqueException.findFieldFromList(ReportParameterDTO.class, "orderNumber"),
					String.valueOf(reportParameterDTO.getOrderNumber()));

		if (StringUtils.hasText(reportParameterDTO.getDefaultValue()))
			UpdateColumnModel.checkDefaultValue(reportParameterDTO.getDefaultValue());

		if (StringUtils.hasText(reportParameterDTO.getListOfValues()))
			UpdateColumnModel.checkListOfValuesQuery(reportParameterDTO.getListOfValues());

		this.modelMapper.map(reportParameterDTO, reportParameter);

		reportParameter = this.databaseService.save(reportParameter, connection);

		return modelMapper.map(reportParameter, ReportParameterDTO.class);
	}

}
