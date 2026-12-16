package rs.formuvia.common.dto;

import java.util.UUID;

import jakarta.persistence.Id;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.common.entity.Translation;
import rs.formuvia.database.annotations.EntityClass;
import rs.formuvia.database.annotations.HideInTable;
import rs.formuvia.database.annotations.InitSort;
import rs.formuvia.utils.RoleList;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EntityClass(value = Translation.class, roles = RoleList.ADMIN)
public class TranslationDTO {

	@Id
	@HideInTable
	private UUID id;

	@NotNull
	@InitSort
	private String code;

	private String eng;

	private String srCyr;

	private String srLatn;
}
