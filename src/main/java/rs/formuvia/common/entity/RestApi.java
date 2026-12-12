package rs.formuvia.common.entity;

import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.model.entity.Model;
import rs.formuvia.report.entity.Report;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "rest_api")
public class RestApi {

	@Id
	private UUID id;

	@JoinColumn(foreignKey = @ForeignKey(name = "fk_rest_api_report"))
	@ManyToOne(cascade = CascadeType.REMOVE)
	private Report report;

	@JoinColumn(foreignKey = @ForeignKey(name = "fk_rest_api_model"))
	@ManyToOne(cascade = CascadeType.REMOVE)
	private Model model;

	@Column(name = "bearer_token", nullable = false)
	private String bearerToken;

	@Column(name = "use_certificate", nullable = false)
	private Boolean useCertificate;

	@Column(name = "certificate", columnDefinition = "text")
	private String certificate;

	@Column
	private String description;

	@Column(name = "can_insert", nullable = false)
	private Boolean canInsert;

	@Column(name = "can_update", nullable = false)
	private Boolean canUpdate;

	@Column(name = "can_delete", nullable = false)
	private Boolean canDelete;

}
