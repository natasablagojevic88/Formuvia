package rs.formuvia.common.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class HomeDTO {

	private List<LastJobsDTO> jobs;

	private List<LastTaskDTO> tasks;

	private List<LastTrackRowsDTO> tracks;

}
