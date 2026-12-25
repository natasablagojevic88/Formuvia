package rs.formuvia.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Envelope;

import rs.formuvia.common.entity.RabbitLog;
import rs.formuvia.common.enums.RabbitDirection;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.model.dto.ModelRabbitDTO;

/**
 * What Formuvia does with a message that arrives in a queue a table listens on:
 * the type of the message is the action (INSERT, UPDATE, DELETE), the link of
 * the table says which actions are allowed, every message is written into
 * rabbit_log as RECEIVE and acknowledged, also when it is refused, and a message
 * with reply_to gets an answer there with the same correlation id. The channel
 * and the database are proxies that keep what was asked of them; the record
 * itself is not written (that is ExecuteRestApi), the database only answers the
 * call with a made-up record.
 */
class RabbitConsumerTest {

	private static final String DEFAULT_LANGUAGE = "default.language";
	private static final String QUEUE = "formuvia.invoice";
	private static final String EXCHANGE = "accounting";
	private static final String ROUTE = "invoice.created";

	private final UUID linkId = UUID.randomUUID();
	private final UUID modelId = UUID.randomUUID();

	/** What happened, in order: "execute", "save", "publish", "ack". */
	private final List<String> calls = new ArrayList<>();
	private final List<RabbitLog> logs = new ArrayList<>();
	private final List<Object[]> published = new ArrayList<>();
	private final List<Long> acks = new ArrayList<>();
	private RuntimeException executeFails;

	private Object languageBefore;
	private List<ModelRabbitDTO> linksBefore;

	private final LinkedHashMap<String, Object> savedRecord = new LinkedHashMap<>(
			Map.of("id", "0199a1b2-0000-7000-8000-000000000001", "number", "2026-001"));

	private final DatabaseService database = (DatabaseService) Proxy.newProxyInstance(
			DatabaseService.class.getClassLoader(), new Class<?>[] { DatabaseService.class },
			(_, method, args) -> switch (method.getName()) {
			case "executeQuery" -> {
				calls.add("execute");
				if (executeFails != null)
					throw executeFails;
				yield savedRecord;
			}
			case "save" -> {
				calls.add("save");
				logs.add((RabbitLog) args[0]);
				yield args[0];
			}
			default -> throw new UnsupportedOperationException(method.getName());
			});

	private final Channel channel = (Channel) Proxy.newProxyInstance(Channel.class.getClassLoader(),
			new Class<?>[] { Channel.class }, (proxy, method, args) -> switch (method.getName()) {
			case "basicPublish" -> {
				calls.add("publish");
				published.add(args);
				yield null;
			}
			case "basicAck" -> {
				calls.add("ack");
				acks.add((Long) args[0]);
				yield null;
			}
			case "toString" -> "channel";
			case "hashCode" -> System.identityHashCode(proxy);
			case "equals" -> proxy == args[0];
			default -> throw new UnsupportedOperationException(method.getName());
			});

	@BeforeEach
	void keep() {
		languageBefore = StaticData.appProperties.get(DEFAULT_LANGUAGE);
		StaticData.appProperties.put(DEFAULT_LANGUAGE, "en-US");
		linksBefore = StaticData.rabbitmqModels;
		StaticData.rabbitmqModels = new ArrayList<>();
	}

	@AfterEach
	void restore() {
		if (languageBefore == null)
			StaticData.appProperties.remove(DEFAULT_LANGUAGE);
		else
			StaticData.appProperties.put(DEFAULT_LANGUAGE, languageBefore);
		StaticData.rabbitmqModels = linksBefore;
	}

	private void link(boolean canInsert, boolean canUpdate, boolean canDelete) {
		ModelRabbitDTO link = new ModelRabbitDTO();
		link.setId(linkId);
		link.setModelId(modelId);
		link.setQueue(QUEUE);
		link.setExchange(EXCHANGE);
		link.setRoute(ROUTE);
		link.setCanInsert(canInsert);
		link.setCanUpdate(canUpdate);
		link.setCanDelete(canDelete);
		link.setActive(true);
		StaticData.rabbitmqModels.add(link);
	}

	private static AMQP.BasicProperties properties(String type, String correlationId, String messageId,
			String replyTo) {
		return new AMQP.BasicProperties.Builder().type(type).correlationId(correlationId).messageId(messageId)
				.replyTo(replyTo).build();
	}

	private void deliver(AMQP.BasicProperties properties, String body) throws Exception {
		RabbitConsumer consumer = new RabbitConsumer(channel, linkId);
		Field field = RabbitConsumer.class.getDeclaredField("databaseService");
		field.setAccessible(true);
		field.set(consumer, database);
		consumer.handleDelivery("tag", new Envelope(7L, false, EXCHANGE, ROUTE), properties,
				body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8));
	}

	private RabbitLog onlyLog() {
		assertEquals(1, logs.size(), "every message leaves exactly one row in rabbit_log");
		return logs.getFirst();
	}

	private void refusedWith(String message) {
		RabbitLog log = onlyLog();
		assertFalse(log.getSuccess());
		assertTrue(log.getErrorMessage().startsWith(message), log.getErrorMessage());
		assertFalse(calls.contains("execute"), "a refused message does not reach the table");
		assertEquals(List.of(7L), acks, "a refused message is acknowledged too, or it would come back for ever");
	}

	@Test
	void anAllowedInsertReachesTheTableAndIsLoggedAsReceived() throws Exception {
		link(true, false, false);
		deliver(properties("INSERT", "run-1", "message-1", null), "{\"number\":\"2026-001\"}");

		RabbitLog log = onlyLog();
		assertTrue(log.getSuccess());
		assertEquals(RabbitDirection.RECEIVE, log.getRabbitDirection());
		assertEquals("INSERT", log.getAction());
		assertEquals("{\"number\":\"2026-001\"}", log.getBody());
		assertEquals(QUEUE, log.getQueue());
		assertEquals(EXCHANGE, log.getExchange());
		assertEquals(ROUTE, log.getRoute());
		assertEquals(linkId, log.getModelRabbit().getId());
		assertEquals("run-1", log.getCorrelationId());
		assertTrue(log.getEnterTime() != null && log.getEndTime() != null);
		assertNull(log.getErrorMessage());
		assertEquals(List.of("execute", "save", "ack"), calls, "without reply_to nothing is published");
	}

	@Test
	void withoutACorrelationIdTheMessageIdIsKept() throws Exception {
		link(true, false, false);
		deliver(properties("INSERT", null, "message-1", null), "{\"number\":\"2026-001\"}");
		assertEquals("message-1", onlyLog().getCorrelationId());
	}

	@Test
	void anUpdateAndADeleteThatAreAllowedGoThrough() throws Exception {
		link(false, true, true);
		deliver(properties("UPDATE", "run-1", null, null), "{\"id\":\"" + UUID.randomUUID() + "\",\"amount\":\"10\"}");
		deliver(properties("DELETE", "run-2", null, null), "{\"id\":\"" + UUID.randomUUID() + "\"}");

		assertEquals(2, logs.size());
		assertTrue(logs.get(0).getSuccess());
		assertTrue(logs.get(1).getSuccess());
		assertEquals(2, calls.stream().filter("execute"::equals).count());
	}

	@Test
	void aTypeThatIsNoActionIsRefused() throws Exception {
		link(true, true, true);
		deliver(properties("invoice.daily", "run-1", null, null), "{\"number\":\"2026-001\"}");
		refusedWith("The message type must be INSERT, UPDATE or DELETE");
	}

	@Test
	void aMessageWithoutATypeIsRefused() throws Exception {
		link(true, true, true);
		deliver(properties(null, "run-1", null, null), "{\"number\":\"2026-001\"}");
		refusedWith("The message type must be INSERT, UPDATE or DELETE");
	}

	@Test
	void anInsertTheLinkDoesNotAllowIsRefused() throws Exception {
		link(false, true, true);
		deliver(properties("INSERT", "run-1", null, null), "{\"number\":\"2026-001\"}");
		refusedWith("This link may not add records");
	}

	@Test
	void anUpdateTheLinkDoesNotAllowIsRefused() throws Exception {
		link(true, false, true);
		deliver(properties("UPDATE", "run-1", null, null), "{\"id\":\"" + UUID.randomUUID() + "\"}");
		refusedWith("This link may not change records");
	}

	@Test
	void aDeleteTheLinkDoesNotAllowIsRefused() throws Exception {
		link(true, true, false);
		deliver(properties("DELETE", "run-1", null, null), "{\"id\":\"" + UUID.randomUUID() + "\"}");
		refusedWith("This link may not delete records");
	}

	@Test
	void aDeleteWithoutTheIdOfTheRecordIsRefused() throws Exception {
		link(true, true, true);
		deliver(properties("DELETE", "run-1", null, null), "{\"number\":\"2026-001\"}");
		refusedWith("The message has no id of the record to delete");
	}

	@Test
	void aMessageWithoutABodyIsRefused() throws Exception {
		link(true, true, true);
		deliver(properties("INSERT", "run-1", null, null), "   ");
		refusedWith("The message has no body");
	}

	@Test
	void aBodyThatIsNotJsonIsRefusedAndAcknowledged() throws Exception {
		link(true, true, true);
		deliver(properties("INSERT", "run-1", null, null), "number=2026-001");

		RabbitLog log = onlyLog();
		assertFalse(log.getSuccess());
		assertTrue(log.getErrorBody() != null && !log.getErrorBody().isBlank());
		assertFalse(calls.contains("execute"));
		assertEquals(List.of(7L), acks);
	}

	@Test
	void aRecordTheTableRefusesIsLoggedWithTheReasonAndAcknowledged() throws Exception {
		link(true, true, true);
		executeFails = new CommonException(400, "noDataFound", null);
		deliver(properties("UPDATE", "run-1", null, null), "{\"id\":\"" + UUID.randomUUID() + "\"}");

		RabbitLog log = onlyLog();
		assertFalse(log.getSuccess());
		assertFalse(log.getErrorMessage().equals("noDataFound"), "the reason is translated, not the bare key");
		assertEquals(List.of(7L), acks);
	}

	@Test
	void withReplyToTheAnswerGoesThereWithTheSameCorrelationId() throws Exception {
		link(true, false, false);
		deliver(properties("INSERT", "run-1", "message-1", "formuvia.invoice.reply"), "{\"number\":\"2026-001\"}");

		assertEquals(List.of("execute", "save", "publish", "ack"), calls,
				"the answer goes after the row in the log and before the acknowledgement");
		Object[] reply = published.getFirst();
		assertEquals("", reply[0], "the answer goes through the default exchange");
		assertEquals("formuvia.invoice.reply", reply[1], "straight into the queue named in reply_to");
		AMQP.BasicProperties properties = (AMQP.BasicProperties) reply[2];
		assertEquals("run-1", properties.getCorrelationId());
		assertEquals("application/json", properties.getContentType());

		@SuppressWarnings("unchecked")
		Map<String, Object> answer = StaticData.JSONB.fromJson(new String((byte[]) reply[3], StandardCharsets.UTF_8),
				LinkedHashMap.class);
		assertEquals(true, answer.get("success"));
		assertNull(answer.get("errorMessage"));
		assertEquals(savedRecord, answer.get("body"), "the answer carries the record as the table saved it");
	}

	@Test
	void theAnswerOfARefusedMessageSaysWhy() throws Exception {
		link(false, false, false);
		deliver(properties("INSERT", null, "message-1", "formuvia.invoice.reply"), "{\"number\":\"2026-001\"}");

		Object[] reply = published.getFirst();
		assertEquals("message-1", ((AMQP.BasicProperties) reply[2]).getCorrelationId(),
				"without a correlation id the answer carries the message id");
		@SuppressWarnings("unchecked")
		Map<String, Object> answer = StaticData.JSONB.fromJson(new String((byte[]) reply[3], StandardCharsets.UTF_8),
				LinkedHashMap.class);
		assertEquals(false, answer.get("success"));
		assertEquals("This link may not add records", answer.get("errorMessage"));
		assertNull(answer.get("body"));
	}
}
