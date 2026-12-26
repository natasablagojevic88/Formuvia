package rs.formuvia.export.utils;

import lombok.Getter;
import lombok.Setter;
import rs.formuvia.report.entity.Report;

@Setter
@Getter
public class ExportReport extends Report {

	private String base64File;
}
