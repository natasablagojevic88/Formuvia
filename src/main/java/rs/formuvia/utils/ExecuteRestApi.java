package rs.formuvia.utils;

import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.entity.RestApi;
import rs.formuvia.common.service.impl.ExecuteWebhookServiceImpl;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.exceptions.NoDataFoundException;
import rs.formuvia.exceptions.WebhookUnauthorizeException;
import rs.formuvia.report.utils.ExecuteReportJson;

public class ExecuteRestApi implements ExecuteQuery<Response> {
	private final HttpServletRequest httpServletRequest;
	private final UUID id;
	private final LinkedHashMap<String, Object> body;

	private DatabaseService databaseService = new DatabaseServiceImpl();

	public ExecuteRestApi(HttpServletRequest httpServletRequest, UUID id, LinkedHashMap<String, Object> body) {
		this.httpServletRequest = httpServletRequest;
		this.id = id;
		this.body = body;
	}

	@Override
	public Response execute(Connection connection) throws Exception {
		RestApi restApi;
		try {
			restApi = this.databaseService.findById(id, RestApi.class, connection);
		} catch (NoDataFoundException e) {
			throw new WebhookUnauthorizeException();
		}

		ExecuteWebhookServiceImpl.checkTokenAndCertitifcate(httpServletRequest, restApi.getBearerToken(),
				restApi.getUseCertificate(), restApi.getCertificate());

		if (StringUtils.notNull(restApi.getReport())) {
			return getResult(restApi.getReport().getId(), body, connection);
		}

		return Response.ok(null, MediaType.APPLICATION_JSON).build();
	}

	private Response getResult(UUID reportId, LinkedHashMap<String, Object> body, Connection connection) {
		ExecuteReportJson executeReportJson = new ExecuteReportJson(httpServletRequest, body, reportId);
		return this.databaseService.executeQuery(executeReportJson, connection);
	}

}
