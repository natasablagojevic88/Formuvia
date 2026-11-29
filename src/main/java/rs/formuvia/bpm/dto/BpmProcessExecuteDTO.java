package rs.formuvia.bpm.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.bpm.entity.BpmProcessExecute;
import rs.formuvia.database.annotations.EntityClass;
import rs.formuvia.utils.RoleList;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EntityClass(value = BpmProcessExecute.class, roles = RoleList.ADMIN)
public class BpmProcessExecuteDTO {

	private UUID id;

	private UUID modelId;

	private UUID modelModelId;

	private UUID dataId;

	private LocalDateTime executeTime;

	private LocalDateTime endTime;

	private Boolean active;
}
