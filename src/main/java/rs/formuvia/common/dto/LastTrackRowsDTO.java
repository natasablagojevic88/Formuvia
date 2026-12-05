package rs.formuvia.common.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.common.enums.TrackAction;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class LastTrackRowsDTO {

	private UUID id;

	private UUID modelId;

	private String name;

	private TrackAction action;

	private LocalDateTime changeTime;

}
