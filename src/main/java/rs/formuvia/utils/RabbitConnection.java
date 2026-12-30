package rs.formuvia.utils;

import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import javax.net.ssl.SSLContext;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import rs.formuvia.administration.dto.RabbitServerDTO;
import rs.formuvia.model.dto.ModelRabbitDTO;
import rs.formuvia.quartz.jobs.ReportJob;

public class RabbitConnection {
	private static Logger logger = LogManager.getLogger(RabbitConnection.class);
	private static final int TIMEOUT_MS = 5000;
	public final static String RABBIT_SERVER_PREFIX_NAME = "formuvia";
	private final static String RABBIT_SERVER_SUFIX_DEFAULT = "local";
	private final static String RABBIT_SERVER_NAME_ENVIROMENT = "HOSTNAME";
	private final static String SINGLE_CONSUMER = "x-single-active-consumer";

	public static void openAll() {
		for (UUID id : new ArrayList<>(StaticData.rabbitConnections.keySet()))
			if (StaticData.rabbitmqs.stream().noneMatch(a -> a.getId().equals(id)))
				closeConnection(id);
		for (RabbitServerDTO rabbitServerDTO : StaticData.rabbitmqs)
			createConnection(rabbitServerDTO);
	}

	public synchronized static Connection getConnection(RabbitServerDTO rabbitServerDTO) {
		if (!checkConnection(rabbitServerDTO.getId()))
			createConnection(rabbitServerDTO);

		return StaticData.rabbitConnections.get(rabbitServerDTO.getId());
	}

	public synchronized static void createConnection(RabbitServerDTO rabbitServerDTO) {
		Connection old = StaticData.rabbitConnections.remove(rabbitServerDTO.getId());
		if (old != null)
			old.abort(TIMEOUT_MS);
		ConnectionFactory connectionFactory = new ConnectionFactory();
		connectionFactory.setHost(rabbitServerDTO.getHost());
		connectionFactory.setPort(rabbitServerDTO.getPort());
		connectionFactory.setVirtualHost(rabbitServerDTO.getVirtualHost());
		connectionFactory.setUsername(rabbitServerDTO.getUsername());
		connectionFactory.setPassword(rabbitServerDTO.getPassword());
		connectionFactory.setConnectionTimeout(TIMEOUT_MS);
		connectionFactory.setAutomaticRecoveryEnabled(true);

		try {
			if (rabbitServerDTO.getUseTls()) {
				connectionFactory.useSslProtocol(SSLContext.getDefault());
				connectionFactory.enableHostnameVerification();
			}
			String name = RABBIT_SERVER_PREFIX_NAME + "@" + Objects
					.requireNonNullElse(System.getenv(RABBIT_SERVER_NAME_ENVIROMENT), RABBIT_SERVER_SUFIX_DEFAULT);
			StaticData.rabbitConnections.put(rabbitServerDTO.getId(), connectionFactory.newConnection(name));
		} catch (Exception e) {
			logger.error(e.getMessage(), e);
		}
	}

	public static Boolean checkConnection(UUID id) {
		if (StaticData.rabbitConnections.get(id) == null)
			return false;

		try (Channel channel = StaticData.rabbitConnections.get(id).createChannel()) {
			return channel.isOpen();
		} catch (Exception e) {
			return false;
		}

	}

	public static void closeAll() {
		for (RabbitServerDTO rabbitServerDTO : StaticData.rabbitmqs)
			closeConnection(rabbitServerDTO.getId());
	}

	public synchronized static void closeConnection(UUID id) {
		Connection old = StaticData.rabbitConnections.remove(id);
		if (old != null)
			old.abort(TIMEOUT_MS);
	}

	public static void createAllQueueAndExchange() {
		for (ModelRabbitDTO modelRabbit : StaticData.rabbitmqModels)
			if (Boolean.TRUE.equals(modelRabbit.getActive()))
				createBidding(modelRabbit);
	}

	public static void createBidding(ModelRabbitDTO modelRabbitDTO) {
		try {
			RabbitServerDTO rabbitServerDTO = ReportJob.findRabbitServerDTO(modelRabbitDTO.getRabbitServerId());

			Connection connection = getConnection(rabbitServerDTO);
			if (connection == null) {
				logger.error("RabbitMQ server " + rabbitServerDTO.getName() + " is not reachable, queue "
						+ modelRabbitDTO.getQueue() + " is not created");
				return;
			}

			if (!checkExistsQueue(connection, modelRabbitDTO.getQueue()))
				try (Channel channel = connection.createChannel()) {

					channel.queueDeclare(modelRabbitDTO.getQueue(), true, false, false, Map.of(SINGLE_CONSUMER, true));
				}

			if (!checkExistsExchange(connection, modelRabbitDTO.getExchange()))
				try (Channel channel = connection.createChannel()) {

					channel.exchangeDeclare(modelRabbitDTO.getExchange(), BuiltinExchangeType.DIRECT, true);
				}

			try (Channel channel = connection.createChannel()) {

				channel.queueBind(modelRabbitDTO.getQueue(), modelRabbitDTO.getExchange(), modelRabbitDTO.getRoute());
			}

		} catch (Exception e) {
			logger.error(e.getMessage(), e);
		}
	}

	public static void deleteBidding(ModelRabbitDTO modelRabbitDTO) {
		try {
			RabbitServerDTO rabbitServerDTO = ReportJob.findRabbitServerDTO(modelRabbitDTO.getRabbitServerId());

			Connection connection = getConnection(rabbitServerDTO);
			if (connection == null) {
				logger.error("RabbitMQ server " + rabbitServerDTO.getName() + " is not reachable, queue "
						+ modelRabbitDTO.getQueue() + " is not delete");
				return;
			}

			if (checkExistsQueue(connection, modelRabbitDTO.getQueue()))
				try (Channel channel = connection.createChannel()) {

					channel.queueDelete(modelRabbitDTO.getQueue());
				}

			if (checkExistsExchange(connection, modelRabbitDTO.getExchange()))
				try (Channel channel = connection.createChannel()) {

					channel.exchangeDelete(modelRabbitDTO.getExchange());
				}

		} catch (Exception e) {
			logger.error(e.getMessage(), e);
		}
	}

	public static Boolean checkExistsQueue(Connection connection, String queue) {
		try (Channel channel = connection.createChannel()) {
			channel.queueDeclarePassive(queue);
			return true;
		} catch (Exception e) {
			return false;
		}

	}

	private static Boolean checkExistsExchange(Connection connection, String exchange) {
		try (Channel channel = connection.createChannel()) {
			channel.exchangeDeclarePassive(exchange);
			return true;
		} catch (Exception e) {
			return false;
		}

	}

}
