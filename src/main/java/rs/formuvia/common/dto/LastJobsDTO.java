package rs.formuvia.common.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.quartz.enums.JobLogStatus;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class LastJobsDTO {

	private String name;

	private JobLogStatus status;

	private LocalDateTime lastEndDate;

}
