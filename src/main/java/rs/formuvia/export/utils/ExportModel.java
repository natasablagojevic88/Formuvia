package rs.formuvia.export.utils;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.model.entity.Model;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ExportModel extends Model {

	private List<ExportModel> children = new ArrayList<>();

}
