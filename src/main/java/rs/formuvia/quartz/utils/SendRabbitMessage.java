package rs.formuvia.quartz.utils;

import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import rs.formuvia.common.entity.RabbitLog;
import rs.formuvia.common.enums.RabbitDirection;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.quartz.entity.JobItem;
import rs.formuvia.utils.RabbitConnection;
import rs.formuvia.utils.StringUtils;

public class SendRabbitMessage implements ExecuteQuery<Void> {

	private final com.rabbitmq.client.Connection rabbitConnection;
	private final UUID jobLogId;
	private final JobItem jobItem;
	private final String jsonText;

	private static final int RABBIT_CONFIRM_TIMEOUT_MS = 5000;

	private DatabaseService databaseService = new DatabaseServiceImpl();

	public SendRabbitMessage(com.rabbitmq.client.Connection rabbitConnection, UUID jobLogId, JobItem jobItem,
			String jsonText) {
		this.rabbitConnection = rabbitConnection;
		this.jobLogId = jobLogId;
		this.jobItem = jobItem;
		this.jsonText = jsonText;
	}

	@Override
	public Void execute(Connection connection) throws Exception {
		LocalDateTime enterTime = LocalDateTime.now();
		try (Channel channel = rabbitConnection.createChannel()) {
			channel.confirmSelect();
			AtomicBoolean returned = new AtomicBoolean(false);
			channel.addReturnListener(_ -> returned.set(true));

			if (StringUtils.hasText(jobItem.getRabbitReplyTo()))
				if (!RabbitConnection.checkExistsQueue(rabbitConnection, jobItem.getRabbitReplyTo()))
					throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "rabbitReplyQueueMissing",
							jobItem.getRabbitReplyTo());

			AMQP.BasicProperties properties = new AMQP.BasicProperties.Builder().contentType(MediaType.APPLICATION_JSON)
					.contentEncoding(StandardCharsets.UTF_8.name()).deliveryMode(2).messageId(jobLogId.toString())
					.type(jobItem.getRabbitType()).replyTo(jobItem.getRabbitReplyTo())
					.correlationId(jobLogId.toString()).timestamp(new Date())
					.appId(RabbitConnection.RABBIT_SERVER_PREFIX_NAME).build();

			channel.basicPublish(jobItem.getRabbitExchange(), jobItem.getRabbitRoute(), true, properties,
					jsonText.getBytes(StandardCharsets.UTF_8));
			channel.waitForConfirmsOrDie(RABBIT_CONFIRM_TIMEOUT_MS);

			if (returned.get())
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "rabbitNotRouted",
						jobItem.getRabbitExchange() + " / " + jobItem.getRabbitRoute());

			RabbitLog rabbitLog = new RabbitLog();
			rabbitLog.setAction(jobItem.getRabbitType());
			rabbitLog.setBody(jsonText);
			rabbitLog.setCorrelationId(jobLogId.toString());
			rabbitLog.setEnterTime(enterTime);
			rabbitLog.setEndTime(LocalDateTime.now());
			rabbitLog.setExchange(jobItem.getRabbitExchange());
			rabbitLog.setRabbitDirection(RabbitDirection.SEND);
			rabbitLog.setRoute(jobItem.getRabbitRoute());
			rabbitLog.setSuccess(true);
			this.databaseService.save(rabbitLog, connection);
		} catch (Exception e) {
			throw new WebApplicationException(e);
		}

		return null;
	}

}
