package rs.formuvia.report.utils;

import java.io.StringReader;
import java.net.HttpURLConnection;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.json.Json;
import jakarta.json.stream.JsonParser;
import jakarta.json.stream.JsonParsingException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.common.service.impl.CommonServiceImpl;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.report.dto.ReportDTO;
import rs.formuvia.report.enums.ReportType;
import rs.formuvia.report.service.impl.ReportPreviewServiceImpl;

public class ExecuteReportJson implements ExecuteQuery<Response> {
	private final HttpServletRequest httpServletRequest;
	private final LinkedHashMap<String, Object> parameters;
	private final UUID reportId;

	private CommonService commonService;
	private DatabaseService databaseService = new DatabaseServiceImpl();

	public ExecuteReportJson(HttpServletRequest httpServletRequest, LinkedHashMap<String, Object> parameters,
			UUID reportId) {
		this.httpServletRequest = httpServletRequest;
		this.parameters = parameters;
		this.reportId = reportId;
		this.commonService = new CommonServiceImpl(this.httpServletRequest);
	}

	@SuppressWarnings("unchecked")
	@Override
	public Response execute(Connection connection) throws Exception {
		ReportDTO reportDTO = ReportPreviewServiceImpl.findReport(reportId);

		if (!reportDTO.getType().equals(ReportType.JSON))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "reportIsNotJson", reportDTO.getType());
		Object[] sqlPart = ReportPreviewServiceImpl.getQueryPart(reportDTO.getSqlQuery());
		String query = sqlPart[0].toString();
		List<String> orderParameters = (List<String>) sqlPart[1];
		Map<Integer, Object> queryParameters = ReportPreviewServiceImpl.createParameters(orderParameters, parameters,
				reportId, commonService);
		List<String> resultList = this.databaseService.executeNativeQuery(query, queryParameters, String.class,
				connection);
		if (resultList.isEmpty() || resultList.getFirst() == null)
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "reportHasNoResult", reportDTO.getType());

		if (resultList.size() > 1)
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "reportJsonOneValue", null);

		String result = resultList.getFirst();
		try (JsonParser parser = Json.createParser(new StringReader(result))) {
			parser.next();
			parser.getValue();
			if (parser.hasNext())
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "reportNotJson", null);
		} catch (JsonParsingException e) {
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "reportNotJson",
					e.getLocation().getLineNumber() + ":" + e.getLocation().getColumnNumber());
		}

		return Response.ok(result, MediaType.APPLICATION_JSON).build();
	}

}
