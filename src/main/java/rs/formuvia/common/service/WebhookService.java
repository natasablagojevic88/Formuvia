package rs.formuvia.common.service;

import java.util.List;
import java.util.UUID;

import rs.formuvia.quartz.dto.WebhookDTO;

public interface WebhookService {

	List<WebhookDTO> getWebhookList(UUID jobId, UUID processId);

	WebhookDTO getUpdate(WebhookDTO itemWebhookDTO, Boolean isJob, Boolean isProcess);

	void getDelete(UUID id);

}
