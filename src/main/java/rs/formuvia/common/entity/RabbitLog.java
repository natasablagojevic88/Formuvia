package rs.formuvia.common.entity;

import java.time.LocalDateTime;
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
import lombok.Getter;
import lombok.Setter;
import rs.formuvia.common.enums.RabbitDirection;
import rs.formuvia.model.entity.ModelRabbit;

@Setter
@Getter
@Entity
@Table(name = "rabbit_log", indexes = { @Index(columnList = "correlation_id", name = "rabbit_log_index_correlation_id"),
		@Index(columnList = "model_rabbit", name = "rabbit_log_model_rabbit_index") })
public class RabbitLog {

	@Id
	private UUID id;

	@JoinColumn(name = "model_rabbit", foreignKey = @ForeignKey(name = "fk_rabbit_log_model_rabbit"))
	@ManyToOne(cascade = CascadeType.REMOVE)
	private ModelRabbit modelRabbit;

	@Column(name = "rabbit_direct", nullable = false)
	private RabbitDirection rabbitDirection;

	@Column
	private String action;

	@Column
	private String queue;

	@Column(name = "correlation_id")
	private String correlationId;

	@Column
	private String exchange;

	@Column
	private String route;

	@Column(name = "enter_time", nullable = false)
	private LocalDateTime enterTime;

	@Column(name = "end_time")
	private LocalDateTime endTime;

	@Column(columnDefinition = "text")
	private String body;

	@Column(nullable = false)
	private Boolean success;

	@Column(name = "error_message", columnDefinition = "text")
	private String errorMessage;

	@Column(name = "error_body", columnDefinition = "text")
	private String errorBody;

}
