package rs.formuvia.model.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.bpm.dto.BpmItemDTO;
import rs.formuvia.bpm.dto.BpmProcessExecuteItemDTO;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class BpmProcessItemPreviewDTO extends BpmProcessExecuteItemDTO {

	private Boolean previousAccepted;

	private BpmItemDTO item;

	private List<BpmProcessItemPreviewDTO> children = new ArrayList<>();

}
