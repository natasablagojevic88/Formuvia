package rs.formuvia.common.dto;

import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.common.entity.SystemConfiguration;
import rs.formuvia.database.annotations.ComboboxList;
import rs.formuvia.database.annotations.EntityClass;
import rs.formuvia.utils.DatabaseListen;
import rs.formuvia.utils.RoleList;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EntityClass(value = SystemConfiguration.class, roles = RoleList.ADMIN)
public class SystemConfigurationDTO {

	private UUID id;

	@NotNull
	private Boolean useMfa = false;

	@ComboboxList(DatabaseListen.listen_smtp)
	private UUID smtpId;

	private String mfaMailSubject;

	private String mfaMailBody;

	@Min(1)
	private Integer maxCount;

}
