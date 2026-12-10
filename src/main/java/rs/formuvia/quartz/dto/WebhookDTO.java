package rs.formuvia.quartz.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.database.annotations.EntityClass;
import rs.formuvia.database.annotations.HideInTable;
import rs.formuvia.database.annotations.InitSort;
import rs.formuvia.quartz.entity.Webhook;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.RoleList;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EntityClass(value = Webhook.class, roles = RoleList.ADMIN, saveUrl = ApiRoute.webhookJob)
public class WebhookDTO {

	@HideInTable
	@InitSort
	private UUID id;

	@HideInTable
	private UUID jobId;

	@HideInTable
	private UUID jobReportId;

	@HideInTable
	private UUID jobModelId;

	@HideInTable
	private UUID processId;

	@InitSort
	private String bearerToken;

	@NotNull
	private Boolean useCertificate;

	private String certificate;

	private String description;

}
