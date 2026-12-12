package rs.formuvia.common.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.common.entity.RestApi;
import rs.formuvia.database.annotations.ComboboxList;
import rs.formuvia.database.annotations.EntityClass;
import rs.formuvia.database.annotations.InitSort;
import rs.formuvia.utils.DatabaseListen;
import rs.formuvia.utils.RoleList;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EntityClass(value = RestApi.class, roles = RoleList.ADMIN)
public class RestApiDTO {

	@InitSort
	private UUID id;

	@ComboboxList(DatabaseListen.listen_report)
	private UUID reportId;

	@ComboboxList(DatabaseListen.listen_model)
	private UUID modelId;

	private String bearerToken;

	@NotNull
	private Boolean useCertificate;

	private String certificate;

	private String description;

	@NotNull
	private Boolean canInsert;

	@NotNull
	private Boolean canUpdate;

	@NotNull
	private Boolean canDelete;

}
