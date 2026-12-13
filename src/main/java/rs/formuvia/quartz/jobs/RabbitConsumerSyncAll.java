package rs.formuvia.quartz.jobs;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

import rs.formuvia.utils.RabbitListen;

public class RabbitConsumerSyncAll implements Job {
	private Logger logger = LogManager.getLogger(getClass());

	@Override
	public void execute(JobExecutionContext context) throws JobExecutionException {
		try {
			RabbitListen.syncAll();
		} catch (Exception e) {
			logger.error(e.getMessage(), e);
		}

	}

}
