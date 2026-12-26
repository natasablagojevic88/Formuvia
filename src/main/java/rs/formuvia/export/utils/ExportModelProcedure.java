package rs.formuvia.export.utils;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.model.entity.ModelProcedure;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ExportModelProcedure extends ModelProcedure {

	private String procedureDefinition;
}
