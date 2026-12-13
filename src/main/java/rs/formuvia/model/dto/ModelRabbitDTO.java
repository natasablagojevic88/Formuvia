package rs.formuvia.model.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import rs.formuvia.database.annotations.EntityClass;
import rs.formuvia.database.annotations.HideInTable;
import rs.formuvia.model.entity.ModelRabbit;
import rs.formuvia.utils.RoleList;

@Setter
@Getter
@EntityClass(value = ModelRabbit.class, roles = RoleList.ADMIN)
public class ModelRabbitDTO {

	@HideInTable
	private UUID id;

	@NotNull
	@HideInTable
	private UUID rabbitServerId;

	private String rabbitServerName;

	@NotNull
	@HideInTable
	private UUID modelId;

	@HideInTable
	private String modelName;

	private String description;

	@NotNull
	private String queue;

	@NotNull
	private String exchange;

	@NotNull
	private String route;

	@NotNull
	private Boolean canInsert;

	@NotNull
	private Boolean canUpdate;

	@NotNull
	private Boolean canDelete;

	@NotNull
	private Boolean active;
}
