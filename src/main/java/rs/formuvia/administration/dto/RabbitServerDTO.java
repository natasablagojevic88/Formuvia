package rs.formuvia.administration.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.administration.entity.RabbitServer;
import rs.formuvia.database.annotations.EntityClass;
import rs.formuvia.database.annotations.HideInTable;
import rs.formuvia.database.annotations.InitSort;
import rs.formuvia.utils.RoleList;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EntityClass(value = RabbitServer.class, roles = RoleList.ADMIN)
public class RabbitServerDTO {

	@HideInTable
	private UUID id;

	@NotNull
	@InitSort
	private String name;

	@NotNull
	private String host;

	@NotNull
	private Integer port;

	@NotNull
	private String virtualHost;

	@NotNull
	private String username;

	@HideInTable
	private String password;

	@NotNull
	@HideInTable
	private Boolean useTls;

}
