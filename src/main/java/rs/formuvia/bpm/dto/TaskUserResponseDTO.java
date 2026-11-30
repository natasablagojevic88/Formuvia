package rs.formuvia.bpm.dto;

import java.util.LinkedHashMap;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.bpm.enums.BpmResponseStatus;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class TaskUserResponseDTO {

	@NotNull
	private BpmResponseStatus status;

	private UUID forwardUserId;

	private String comment;

	private LinkedHashMap<String, Object> data = new LinkedHashMap<>();
}
