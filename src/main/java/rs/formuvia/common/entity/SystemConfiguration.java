package rs.formuvia.common.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.administration.entity.Smtp;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "system_configuration")
public class SystemConfiguration {

	@Id
	private UUID id;

	@Column(name = "use_mfa", nullable = false)
	private Boolean useMfa;

	@JoinColumn(foreignKey = @ForeignKey(name = "fk_system_configuration_smtp"))
	private Smtp smtp;

	@Column(name = "mfa_mail_subject")
	private String mfaMailSubject;

	@Column(name = "mfa_mail_body", columnDefinition = "text")
	private String mfaMailBody;

	@Column(name = "max_count")
	private Integer maxCount;

}
