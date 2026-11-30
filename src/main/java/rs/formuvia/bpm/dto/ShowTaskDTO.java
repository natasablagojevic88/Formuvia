package rs.formuvia.bpm.dto;

import lombok.Getter;
import lombok.Setter;
import rs.formuvia.model.dto.ObjectFormDTO;

@Setter
@Getter
public class ShowTaskDTO {

	private String taskName;

	private ObjectFormDTO form;

	private Boolean isAssigned;

	private String taskGroup;
}
