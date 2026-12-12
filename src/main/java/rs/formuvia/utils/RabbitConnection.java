package rs.formuvia.utils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;

import javax.net.ssl.SSLContext;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import jakarta.ws.rs.WebApplicationException;
import rs.formuvia.administration.dto.RabbitServerDTO;

public class RabbitConnection {
	private static Logger logger = LogManager.getLogger(RabbitConnection.class);
	private static final int TIMEOUT_MS = 5000;
	public final static String RABBIT_SERVER_PREFIX_NAME = "formuvia";
	private final static String RABBIT_SERVER_SUFIX_DEFAULT = "local";
	private final static String RABBIT_SERVER_NAME_ENVIROMENT = "HOSTNAME";

	public static void openAll() {
		for (UUID id : new ArrayList<>(StaticData.rabbitConnections.keySet()))
			if (StaticData.rabbitmqs.stream().noneMatch(a -> a.getId().equals(id)))
				closeConnection(id);
		for (RabbitServerDTO rabbitServerDTO : StaticData.rabbitmqs)
			createConnection(rabbitServerDTO);
	}

	public static Connection getConnection(RabbitServerDTO rabbitServerDTO) {
		if (!checkConnection(rabbitServerDTO.getId()))
			createConnection(rabbitServerDTO);

		return StaticData.rabbitConnections.get(rabbitServerDTO.getId());
	}

	public static void createConnection(RabbitServerDTO rabbitServerDTO) {
		if (checkConnection(rabbitServerDTO.getId())) {
			try {
				StaticData.rabbitConnections.get(rabbitServerDTO.getId()).close();
				StaticData.rabbitConnections.remove(rabbitServerDTO.getId());
			} catch (IOException e) {
				logger.error(e.getMessage(), e);
				throw new WebApplicationException(e);
			}
		}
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

	public static void closeConnection(UUID id) {
		if (!checkConnection(id))
			return;

		try {
			StaticData.rabbitConnections.get(id).close();

		} catch (Exception e) {
			logger.error(e.getMessage(), e);

		}

		StaticData.rabbitConnections.remove(id);
	}

}
