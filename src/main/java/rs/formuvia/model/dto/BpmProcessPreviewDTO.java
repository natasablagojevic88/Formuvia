package rs.formuvia.model.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.bpm.dto.BpmProcessExecuteDTO;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class BpmProcessPreviewDTO extends BpmProcessExecuteDTO {

	List<BpmProcessItemPreviewDTO> items = new ArrayList<>();
}
