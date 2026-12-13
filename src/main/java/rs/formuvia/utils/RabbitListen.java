package rs.formuvia.utils;

import java.util.ArrayList;
import java.util.UUID;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;

import rs.formuvia.model.dto.ModelRabbitDTO;
import rs.formuvia.quartz.jobs.ReportJob;

public class RabbitListen {
	private static Logger logger = LogManager.getLogger(RabbitListen.class);

	private static final Integer BASIC_QOS = 1;

	public static void createAllListeners() {
		for (ModelRabbitDTO modelRabbitDTO : StaticData.rabbitmqModels) {
			if (!modelRabbitDTO.getActive())
				continue;
			createListen(modelRabbitDTO);
		}
	}

	public static synchronized void syncAll() {
		for (UUID id : new ArrayList<>(StaticData.rabbitChannels.keySet()))
			if (StaticData.rabbitmqModels.stream()
					.noneMatch(a -> a.getId().equals(id) && Boolean.TRUE.equals(a.getActive())))
				stop(id);
		for (ModelRabbitDTO link : StaticData.rabbitmqModels)
			if (Boolean.TRUE.equals(link.getActive()))
				createListen(link); // it already returns when the link is listened
	}

	private static Boolean isListening(UUID id) {
		if (StaticData.rabbitChannels.get(id) == null)
			return false;

		try {
			Channel channel = StaticData.rabbitChannels.get(id);

			return channel.isOpen();
		} catch (Exception e) {
			return false;
		}
	}

	public synchronized static void createListen(ModelRabbitDTO modelRabbitDTO) {

		if (isListening(modelRabbitDTO.getId()))
			return;

		try {
			Connection connection = RabbitConnection
					.getConnection(ReportJob.findRabbitServerDTO(modelRabbitDTO.getRabbitServerId()));

			Channel channel = connection.createChannel();
			channel.basicQos(BASIC_QOS);
			channel.basicConsume(modelRabbitDTO.getQueue(), false, new RabbitConsumer(channel, modelRabbitDTO.getId()));
			StaticData.rabbitChannels.put(modelRabbitDTO.getId(), channel);
		} catch (Exception e) {
			logger.error(e.getMessage(), e);
		}
	}

	public static synchronized void stop(UUID id) {
		Channel channel = StaticData.rabbitChannels.remove(id);
		if (channel != null)
			try {
				channel.abort();
			} catch (Exception ignore) {
			}
	}

	public static void stopAll() {
		for (ModelRabbitDTO modelRabbitDTO : StaticData.rabbitmqModels) {
			if (!modelRabbitDTO.getActive())
				continue;
			stop(modelRabbitDTO.getId());
		}
	}
}
