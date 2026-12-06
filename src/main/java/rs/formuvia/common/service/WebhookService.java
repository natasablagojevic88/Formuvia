package rs.formuvia.common.service;

import java.util.UUID;

import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;
import rs.formuvia.quartz.dto.WebhookDTO;

public interface WebhookService {

	DatabaseTable<WebhookDTO> getWebhookTable(DatabaseParameter databaseParameter, UUID jobId, UUID processId);

	String getRandomToken();

	WebhookDTO getUpdate(WebhookDTO itemWebhookDTO, Boolean isJob, Boolean isProcess);

	void getDelete(UUID id);

}
