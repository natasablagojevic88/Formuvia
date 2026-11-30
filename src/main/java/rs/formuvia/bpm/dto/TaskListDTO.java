package rs.formuvia.bpm.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class TaskListDTO {

	private UUID id;

	private String taskName;

	private LocalDateTime enterTime;

	private Boolean isAssignedByMe;

	private String bpmGroup;

}
