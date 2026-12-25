package rs.formuvia.bpm.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "bpm_process_execute", indexes = {
		@Index(columnList = "data_id", name = "bpm_process_execute_data_index"),
		@Index(columnList = "model", name = "bpm_process_execute_model_index") })
public class BpmProcessExecute {

	@Id
	private UUID id;

	@JoinColumn(nullable = false, foreignKey = @ForeignKey(name = "fk_bpm_process_execute_model"))
	private BpmModel model;

	@Column(name = "data_id", nullable = false)
	private UUID dataId;

	@Column(name = "execute_time", nullable = false)
	private LocalDateTime executeTime;

	@Column(name = "end_time")
	private LocalDateTime endTime;

	@Column(nullable = false)
	private Boolean active;
}
