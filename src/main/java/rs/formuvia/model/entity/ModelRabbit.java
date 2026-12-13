package rs.formuvia.model.entity;

import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.administration.entity.RabbitServer;

@Setter
@Getter
@Entity
@Table(name = "model_rabbit", uniqueConstraints = {
		@UniqueConstraint(columnNames = { "rabbit_server", "queue" }, name = "model_rabbit_unique1"),
		@UniqueConstraint(columnNames = { "rabbit_server",
				"exchange" }, name = "model_rabbit_unique2") }, indexes = @Index(columnList = "model", name = "model_rabbit_index_model"))
@NoArgsConstructor
@AllArgsConstructor
public class ModelRabbit {

	public ModelRabbit(UUID id) {
		this.id = id;
	}

	@Id
	private UUID id;

	@JoinColumn(name = "rabbit_server", nullable = false, foreignKey = @ForeignKey(name = "fk_model_rabbit_server"))
	private RabbitServer rabbitServer;

	@JoinColumn(nullable = false, foreignKey = @ForeignKey(name = "fk_model_rabbit_model"))
	@ManyToOne(cascade = CascadeType.REMOVE)
	private Model model;

	@Column
	private String description;

	@Column
	private String queue;

	@Column
	private String exchange;

	@Column
	private String route;

	@Column(name = "can_insert", nullable = false)
	private Boolean canInsert;

	@Column(name = "can_update", nullable = false)
	private Boolean canUpdate;

	@Column(name = "can_delete", nullable = false)
	private Boolean canDelete;

	@Column(nullable = false)
	private Boolean active;
}
