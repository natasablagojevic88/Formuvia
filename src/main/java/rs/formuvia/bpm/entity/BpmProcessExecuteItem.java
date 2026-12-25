package rs.formuvia.bpm.entity;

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
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.administration.entity.AppUser;
import rs.formuvia.bpm.enums.BpmExecuteStatus;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "bpm_process_execute_item", indexes = {
		@Index(columnList = "process_execute", name = "bpm_process_execute_item_index_process"),
		@Index(columnList = "task_user,bpm_item", name = "bpm_process_execute_item_index2") })
public class BpmProcessExecuteItem {

	@Id
	private UUID id;

	@JoinColumn(name = "process_execute", nullable = false, foreignKey = @ForeignKey(name = "fk_bpm_process_execute_item_execute"))
	@ManyToOne(cascade = CascadeType.REMOVE)
	private BpmProcessExecute processExecute;

	@JoinColumn(name = "bpm_item", nullable = false, foreignKey = @ForeignKey(name = "fk_bpm_process_execute_item_bpm_item"))
	private BpmItem bpmItem;

	@Column(name = "enter_time", nullable = false)
	private LocalDateTime enterTime;

	@JoinColumn(name = "task_user", foreignKey = @ForeignKey(name = "fk_bpm_process_execute_item_task_user"))
	private AppUser taskUser;

	@JoinColumn(name = "task_group", foreignKey = @ForeignKey(name = "fk_bpm_process_execute_item_group"))
	private BpmGroup taskGroup;

	@JoinColumn(foreignKey = @ForeignKey(name = "fk_bpm_process_execute_item_parent"))
	private BpmProcessExecuteItem parent;

	@Column(nullable = false)
	private BpmExecuteStatus status;

	@Column(name = "end_time")
	private LocalDateTime endTime;

	@Column(columnDefinition = "text")
	private String comment;

	@Column(columnDefinition = "text")
	private String error;

	@Column(name = "body_error", columnDefinition = "text")
	private String bodyError;

}
