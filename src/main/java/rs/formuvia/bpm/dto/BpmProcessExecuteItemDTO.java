package rs.formuvia.bpm.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.bpm.entity.BpmProcessExecuteItem;
import rs.formuvia.bpm.enums.BpmExecuteStatus;
import rs.formuvia.database.annotations.EntityClass;
import rs.formuvia.utils.RoleList;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EntityClass(value = BpmProcessExecuteItem.class, roles = RoleList.ADMIN)
public class BpmProcessExecuteItemDTO {

	private UUID id;

	private UUID processExecuteId;

	private UUID bpmItemId;

	private String bpmItemName;

	private LocalDateTime enterTime;

	private UUID taskUserId;

	private String taskUserName;

	private String taskUserSurname;

	private UUID taskGroupId;

	private String taskGroupName;

	private UUID parentId;

	private BpmExecuteStatus status;

	private LocalDateTime endTime;

	private String comment;

	private String error;

	private String bodyError;

}
