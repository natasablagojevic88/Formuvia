package rs.formuvia.export.utils;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.model.entity.ModelColumn;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ExportModelColumn extends ModelColumn {

	private String functionDefition;
}
