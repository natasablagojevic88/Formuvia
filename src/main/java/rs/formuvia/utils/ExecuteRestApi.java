package rs.formuvia.utils;

import java.net.HttpURLConnection;
import java.sql.Connection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.entity.RestApi;
import rs.formuvia.common.enums.TrackAction;
import rs.formuvia.common.service.impl.ExecuteWebhookServiceImpl;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.service.impl.SqlQueryWriterServiceImpl;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.NoDataFoundException;
import rs.formuvia.exceptions.WebhookUnauthorizeException;
import rs.formuvia.model.utils.DeleteObject;
import rs.formuvia.model.utils.ObjectRow;
import rs.formuvia.model.utils.UpdateObject;
import rs.formuvia.report.utils.ExecuteReportJson;

public class ExecuteRestApi implements ExecuteQuery<Response> {
	private final HttpServletRequest httpServletRequest;
	private final UUID id;
	private final LinkedHashMap<String, Object> body;
	private final TrackAction trackAction;
	private final UUID dataId;

	private DatabaseService databaseService = new DatabaseServiceImpl();

	public ExecuteRestApi(HttpServletRequest httpServletRequest, UUID id, LinkedHashMap<String, Object> body,
			TrackAction trackAction, UUID dataId) {
		this.httpServletRequest = httpServletRequest;
		this.id = id;
		this.body = body;
		this.trackAction = trackAction;
		this.dataId = dataId;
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
			if (!this.trackAction.equals(TrackAction.INSERT))
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "restApiActionNotAllowed", null);

			return getResultReport(restApi.getReport().getId(), body == null ? new LinkedHashMap<>() : body,
					connection);
		}

		if (StringUtils.notNull(restApi.getModel())) {
			switch (this.trackAction) {
			case DELETE:
				if (!restApi.getCanDelete())
					throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "restApiActionNotAllowed", null);

				if (StringUtils.isNull(this.dataId))
					throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "restApiDataIdIsNull", null);
				break;
			case INSERT:
				if (!restApi.getCanInsert())
					throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "restApiActionNotAllowed", null);
				break;
			case UPDATE:
				if (!restApi.getCanUpdate())
					throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "restApiActionNotAllowed", null);
				break;

			}

			if (this.trackAction.equals(TrackAction.DELETE))
				return getResultModelDelete(httpServletRequest, dataId, connection, restApi.getModel().getId());

			if (StringUtils.isNull(body))
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "restApiNoBodyFound", null);

			return getResultModel(this.httpServletRequest, body, connection, restApi.getModel().getId(),
					this.trackAction);
		}

		return Response.ok(null, MediaType.APPLICATION_JSON).build();
	}

	private Response getResultReport(UUID reportId, LinkedHashMap<String, Object> body, Connection connection) {
		ExecuteReportJson executeReportJson = new ExecuteReportJson(httpServletRequest, body, reportId);
		return this.databaseService.executeQuery(executeReportJson, connection);
	}

	private Response getResultModel(HttpServletRequest httpServletRequest, LinkedHashMap<String, Object> body,
			Connection connection, UUID modelId, TrackAction trackAction) {

		if (trackAction.equals(TrackAction.INSERT)
				&& StringUtils.notNull(body.get(SqlQueryWriterServiceImpl.defaultIdColumn)))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "restApiNotAllowInsert", null);

		if (trackAction.equals(TrackAction.UPDATE)
				&& StringUtils.isNull(body.get(SqlQueryWriterServiceImpl.defaultIdColumn)))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "restApiNotAllowUpdate", null);

		if (TrackAction.UPDATE.equals(trackAction)) {
			ObjectRow objectRow = new ObjectRow(httpServletRequest,
					UUID.fromString(body.get(SqlQueryWriterServiceImpl.defaultIdColumn).toString()), modelId, false);
			LinkedHashMap<String, Object> currentRow = this.databaseService.executeQuery(objectRow, connection);

			Iterator<String> itr = currentRow.keySet().iterator();
			while (itr.hasNext()) {
				String key = itr.next();

				if (body.containsKey(key))
					continue;

				body.put(key, currentRow.get(key));
			}
		}

		UpdateObject updateObject = new UpdateObject(httpServletRequest, body, modelId, false, false);
		LinkedHashMap<String, Object> response = this.databaseService.executeQuery(updateObject, connection);

		return Response.ok(response, MediaType.APPLICATION_JSON).build();
	}

	private Response getResultModelDelete(HttpServletRequest httpServletRequest, UUID dataId, Connection connection,
			UUID modelId) {
		DeleteObject deleteObject = new DeleteObject(this.httpServletRequest, modelId, dataId, false);
		this.databaseService.executeQuery(deleteObject, connection);
		return Response.noContent().build();
	}

}
