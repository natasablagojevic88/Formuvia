package rs.formuvia.quartz.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ReturnCallback;

import rs.formuvia.common.entity.RabbitLog;
import rs.formuvia.common.enums.RabbitDirection;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.quartz.entity.JobItem;
import rs.formuvia.utils.CustomDefaultExceptionMapper;
import rs.formuvia.utils.RabbitConnection;

/**
 * What a job of the kind RABBITMQ_SEND puts on the wire: one persistent JSON
 * message whose message id and correlation id are the id of the run, with
 * reply_to and type only when the job has them, published as mandatory and
 * counted as sent only when RabbitMQ confirms it and no queue returned it. A
 * sent message leaves a SEND row in rabbit_log; a message that does not go out
 * leaves none (the run keeps the error). RabbitMQ and the database are proxies
 * that keep what was asked of them.
 */
class SendRabbitMessageTest {

	private final UUID jobLogId = UUID.randomUUID();
	private final String json = "{\"invoices\":[{\"number\":\"2026-001\",\"partner\":\"Šumadija d.o.o.\"}]}";

	/** Queues that exist on the made-up server. */
	private Set<String> queues = Set.of("formuvia.invoice.reply");
	private boolean returnedByTheExchange;
	private boolean confirmTimesOut;

	private final List<String> calls = new ArrayList<>();
	private final List<Object[]> published = new ArrayList<>();
	private final List<RabbitLog> logs = new ArrayList<>();

	private final DatabaseService database = (DatabaseService) Proxy.newProxyInstance(
			DatabaseService.class.getClassLoader(), new Class<?>[] { DatabaseService.class },
			(_, method, args) -> switch (method.getName()) {
			case "save" -> {
				logs.add((RabbitLog) args[0]);
				yield args[0];
			}
			default -> throw new UnsupportedOperationException(method.getName());
			});

	private Channel channel() {
		List<ReturnCallback> returns = new ArrayList<>();
		return (Channel) Proxy.newProxyInstance(Channel.class.getClassLoader(), new Class<?>[] { Channel.class },
				(proxy, method, args) -> {
					calls.add(method.getName());
					return switch (method.getName()) {
					case "confirmSelect", "queueDeclarePassive" -> {
						if (method.getName().equals("queueDeclarePassive") && !queues.contains(args[0]))
							throw new IOException("NOT_FOUND - no queue '" + args[0] + "' in vhost '/'");
						yield null;
					}
					case "addReturnListener" -> {
						returns.add((ReturnCallback) args[0]);
						yield null;
					}
					case "basicPublish" -> {
						published.add(args);
						if (returnedByTheExchange)
							returns.forEach(a -> a.handle(null));
						yield null;
					}
					case "waitForConfirmsOrDie" -> {
						if (confirmTimesOut)
							throw new TimeoutException();
						yield null;
					}
					case "close" -> null;
					case "toString" -> "channel";
					case "hashCode" -> System.identityHashCode(proxy);
					case "equals" -> proxy == args[0];
					default -> throw new UnsupportedOperationException(method.getName());
					};
				});
	}

	private final Connection rabbit = (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
			new Class<?>[] { Connection.class }, (proxy, method, args) -> switch (method.getName()) {
			case "createChannel" -> channel();
			case "toString" -> "connection";
			case "hashCode" -> System.identityHashCode(proxy);
			case "equals" -> proxy == args[0];
			default -> throw new UnsupportedOperationException(method.getName());
			});

	private static JobItem job(String replyTo, String type) {
		JobItem job = new JobItem();
		job.setId(UUID.randomUUID());
		job.setName("Unsent invoices to accounting");
		job.setRabbitExchange("accounting");
		job.setRabbitRoute("invoice.created");
		job.setRabbitReplyTo(replyTo);
		job.setRabbitType(type);
		return job;
	}

	private void send(JobItem job) throws Exception {
		SendRabbitMessage send = new SendRabbitMessage(rabbit, jobLogId, job, json);
		Field field = SendRabbitMessage.class.getDeclaredField("databaseService");
		field.setAccessible(true);
		field.set(send, database);
		send.execute(null);
	}

	private static Exception last(Exception exception) {
		return CustomDefaultExceptionMapper.getLastException(exception);
	}

	@Test
	void theMessageCarriesTheIdOfTheRunAndWhatTheJobSays() throws Exception {
		send(job("formuvia.invoice.reply", "invoice.daily"));

		assertEquals(1, published.size());
		Object[] message = published.getFirst();
		assertEquals("accounting", message[0]);
		assertEquals("invoice.created", message[1]);
		assertEquals(true, message[2], "mandatory: a message no queue takes comes back instead of being dropped");
		AMQP.BasicProperties properties = (AMQP.BasicProperties) message[3];
		assertEquals("application/json", properties.getContentType());
		assertEquals("UTF-8", properties.getContentEncoding());
		assertEquals(2, properties.getDeliveryMode(), "kept on disk");
		assertEquals(jobLogId.toString(), properties.getMessageId());
		assertEquals(jobLogId.toString(), properties.getCorrelationId(), "an answer is matched to the run by it");
		assertEquals("formuvia.invoice.reply", properties.getReplyTo());
		assertEquals("invoice.daily", properties.getType());
		assertEquals(RabbitConnection.RABBIT_SERVER_PREFIX_NAME, properties.getAppId());
		assertNotNull(properties.getTimestamp());
		assertEquals(json, new String((byte[]) message[4], StandardCharsets.UTF_8), "the JSON as the report gave it");
	}

	@Test
	void withoutReplyToAndTypeTheMessageGoesWithoutThemAndNoQueueIsAskedFor() throws Exception {
		send(job(null, null));

		AMQP.BasicProperties properties = (AMQP.BasicProperties) published.getFirst()[3];
		assertNull(properties.getReplyTo());
		assertNull(properties.getType());
		assertTrue(!calls.contains("queueDeclarePassive"));
	}

	@Test
	void aSentMessageIsLoggedAsSend() throws Exception {
		send(job("formuvia.invoice.reply", "invoice.daily"));

		assertEquals(1, logs.size());
		RabbitLog log = logs.getFirst();
		assertEquals(RabbitDirection.SEND, log.getRabbitDirection());
		assertEquals(jobLogId.toString(), log.getCorrelationId(), "the row of the log is tied to the run");
		assertEquals(json, log.getBody());
		assertEquals("accounting", log.getExchange());
		assertEquals("invoice.created", log.getRoute());
		assertEquals("invoice.daily", log.getAction());
		assertEquals(true, log.getSuccess());
		assertNotNull(log.getEnterTime());
		assertNull(log.getModelRabbit(), "a message that is sent belongs to no link of a table");
	}

	@Test
	void theMessageIsCountedOnlyAfterRabbitMqConfirmsIt() throws Exception {
		send(job(null, null));
		assertTrue(calls.indexOf("confirmSelect") < calls.indexOf("basicPublish"));
		assertTrue(calls.indexOf("basicPublish") < calls.indexOf("waitForConfirmsOrDie"));
	}

	@Test
	void aMessageNoQueueTakesIsAnErrorAndIsNotLogged() {
		returnedByTheExchange = true;
		Exception exception = assertThrows(Exception.class, () -> send(job(null, null)));

		Exception cause = last(exception);
		assertTrue(cause instanceof CommonException, cause.toString());
		assertEquals("rabbitNotRouted", ((CommonException) cause).getInMessage());
		assertEquals("accounting / invoice.created", ((CommonException) cause).getInObject());
		assertTrue(logs.isEmpty());
	}

	@Test
	void aMessageRabbitMqDoesNotConfirmIsAnErrorAndIsNotLogged() {
		confirmTimesOut = true;
		assertThrows(Exception.class, () -> send(job(null, null)));
		assertTrue(logs.isEmpty());
	}

	@Test
	void withAReplyQueueThatDoesNotExistNothingIsSent() {
		queues = Set.of();
		assertThrows(Exception.class, () -> send(job("formuvia.invoice.reply", null)));
		assertTrue(published.isEmpty(), "the answer would have nowhere to go");
		assertTrue(logs.isEmpty());
	}

	@Disabled("SendRabbitMessage checks the reply queue with queueDeclarePassive on the channel it sends with; "
			+ "a missing queue comes back as the raw IOException of the client (NOT_FOUND - no queue ...), not as "
			+ "a translated message. Proposed: RabbitConnection.checkExistsQueue (its own channel) and "
			+ "CommonException(400, \"rabbitReplyQueueMissing\", replyTo); the key is in resource_bundle_error_*.")
	@Test
	void aReplyQueueThatDoesNotExistIsNamedInTheError() {
		queues = Set.of();
		Exception cause = last(assertThrows(Exception.class, () -> send(job("formuvia.invoice.reply", null))));
		assertTrue(cause instanceof CommonException, cause.toString());
		assertEquals("rabbitReplyQueueMissing", ((CommonException) cause).getInMessage());
		assertEquals("formuvia.invoice.reply", ((CommonException) cause).getInObject());
	}

	@Disabled("The SEND row gets no end_time (a RECEIVE row does), and enter_time is taken only after "
			+ "RabbitMQ confirmed the message. Proposed: enterTime before createChannel, endTime after the confirm.")
	@Test
	void theSendRowHasWhenItStartedAndEnded() throws Exception {
		send(job(null, null));
		RabbitLog log = logs.getFirst();
		assertNotNull(log.getEndTime());
		assertTrue(!log.getEnterTime().isAfter(log.getEndTime()));
	}
}
