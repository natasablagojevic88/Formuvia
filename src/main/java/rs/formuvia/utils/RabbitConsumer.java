package rs.formuvia.utils;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.DefaultConsumer;
import com.rabbitmq.client.Envelope;

import jakarta.ws.rs.core.MediaType;
import rs.formuvia.common.entity.RabbitLog;
import rs.formuvia.common.enums.RabbitDirection;
import rs.formuvia.common.enums.TrackAction;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.service.impl.SqlQueryWriterServiceImpl;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.model.dto.ModelRabbitDTO;
import rs.formuvia.model.entity.ModelRabbit;

public class RabbitConsumer extends DefaultConsumer {

	private final Channel channel;
	private final UUID modelRabbitId;

	private DatabaseService databaseService = new DatabaseServiceImpl();
	private Logger logger = LogManager.getLogger(RabbitConsumer.class);

	private final String RESPONSE_SUCCESS = "success";
	private final String RESPONSE_BODY = "body";
	private final String RESPONSE_ERROR_MESSAGE = "errorMessage";

	public RabbitConsumer(Channel channel, UUID modelRabbitId) {
		super(channel);
		this.channel = channel;
		this.modelRabbitId = modelRabbitId;

	}

	@SuppressWarnings("unchecked")
	@Override
	public void handleDelivery(String consumerTag, Envelope envelope, AMQP.BasicProperties properties, byte[] body)
			throws IOException {

		RabbitLog rabbitLog = new RabbitLog();
		rabbitLog.setEnterTime(LocalDateTime.now());
		LinkedHashMap<String, Object> responseBody = null;
		try {
			rabbitLog.setAction(properties.getType());
			rabbitLog.setBody(new String(body, StandardCharsets.UTF_8));

			rabbitLog.setRabbitDirection(RabbitDirection.RECEIVE);
			rabbitLog.setExchange(envelope.getExchange());
			rabbitLog.setRoute(envelope.getRoutingKey());
			ModelRabbitDTO rabitModel = StaticData.rabbitmqModels.stream()
					.filter(a -> a.getId().equals(this.modelRabbitId)).findFirst().get();
			rabbitLog.setQueue(rabitModel.getQueue());
			rabbitLog.setModelRabbit(new ModelRabbit(modelRabbitId));
			rabbitLog
					.setCorrelationId(StringUtils.hasText(properties.getCorrelationId()) ? properties.getCorrelationId()
							: properties.getMessageId());

			if (!Arrays.asList(TrackAction.values()).stream().map(a -> a.name()).toList()
					.contains(rabbitLog.getAction()))
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "rabbitWrongType", null);

			if (StringUtils.isNull(rabbitLog.getBody()))
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "rabbitNoBody", null);

			LinkedHashMap<String, Object> inBody = StaticData.JSONB.fromJson(rabbitLog.getBody(), LinkedHashMap.class);

			TrackAction trackAction = Enum.valueOf(TrackAction.class, rabbitLog.getAction());

			switch (trackAction) {
			case DELETE:
				if (!rabitModel.getCanDelete())
					throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "rabbitDeleteNotAllowed", null);
				getDelete(rabitModel.getModelId(), inBody);
				break;
			case INSERT:
				if (!rabitModel.getCanInsert())
					throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "rabbitInsertNotAllowed", null);
				responseBody = insertOrUpdate(rabitModel.getModelId(), inBody, trackAction);
				break;
			case UPDATE:
				if (!rabitModel.getCanUpdate())
					throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "rabbitUpdateNotAllowed", null);
				responseBody = insertOrUpdate(rabitModel.getModelId(), inBody, trackAction);
				break;

			}

			rabbitLog.setSuccess(true);

		} catch (Exception e) {
			logger.error(e.getMessage(), e);
			Exception lastException = CustomDefaultExceptionMapper.getLastException(e);

			rabbitLog.setSuccess(false);
			rabbitLog.setErrorMessage(getMessageFromMapper(lastException));
			rabbitLog.setErrorBody(RabbitConsumer.createMessageLines(lastException));
		}
		rabbitLog.setEndTime(LocalDateTime.now());

		this.databaseService.save(rabbitLog);

		if (StringUtils.hasText(properties.getReplyTo())) {

			LinkedHashMap<String, Object> response = new LinkedHashMap<>();
			response.put(this.RESPONSE_SUCCESS, rabbitLog.getSuccess());
			response.put(this.RESPONSE_ERROR_MESSAGE, rabbitLog.getErrorMessage());
			response.put(this.RESPONSE_BODY, responseBody);
			String correlationId = StringUtils.hasText(properties.getCorrelationId()) ? properties.getCorrelationId()
					: properties.getMessageId();
			AMQP.BasicProperties props = new AMQP.BasicProperties.Builder().correlationId(correlationId)
					.contentType(MediaType.APPLICATION_JSON).contentEncoding(StandardCharsets.UTF_8.name()).build();

			channel.basicPublish("", properties.getReplyTo(), props,
					StaticData.JSONB.toJson(response).getBytes(StandardCharsets.UTF_8));
		}

		this.channel.basicAck(envelope.getDeliveryTag(), false);

	}

	public static String getMessageFromMapper(Exception exception) {
		ErrorDetail errorDetail = (ErrorDetail) new CustomDefaultExceptionMapper().toResponse(exception).getEntity();
		return errorDetail.getMessage();
	}

	public static String createMessageLines(Exception exception) {
		return Arrays.stream(CustomDefaultExceptionMapper.getLastException(exception).getStackTrace())
				.map(Object::toString).collect(Collectors.joining("\n"));
	}

	@SuppressWarnings("unchecked")
	private LinkedHashMap<String, Object> insertOrUpdate(UUID modelId, LinkedHashMap<String, Object> inBody,
			TrackAction action) {

		return this.databaseService.executeQuery(connection -> (LinkedHashMap<String, Object>) ExecuteRestApi
				.getResultModel(null, inBody, connection, modelId, action).getEntity());

	}

	private void getDelete(UUID modelId, LinkedHashMap<String, Object> inBody) {
		if (StringUtils.isNull(inBody.get(SqlQueryWriterServiceImpl.defaultIdColumn)))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "rabbitDeleteNoIdEntered", inBody);

		UUID dataId = UUID.fromString(inBody.get(SqlQueryWriterServiceImpl.defaultIdColumn).toString());

		this.databaseService
				.executeQuery(connection -> ExecuteRestApi.getResultModelDelete(null, dataId, connection, modelId));
	}

}
