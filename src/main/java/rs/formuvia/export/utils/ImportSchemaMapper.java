package rs.formuvia.export.utils;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import lombok.Getter;
import lombok.Setter;
import rs.formuvia.administration.entity.RabbitServer;
import rs.formuvia.administration.entity.Role;
import rs.formuvia.administration.entity.Smtp;
import rs.formuvia.model.entity.Model;
import rs.formuvia.model.entity.ModelColumn;
import rs.formuvia.report.entity.Report;
import rs.formuvia.report.entity.ReportGroup;

@Setter
@Getter
public class ImportSchemaMapper {

	private Map<UUID, UUID> roles = new HashMap<>();
	private Map<UUID, UUID> models = new HashMap<>();
	private Map<UUID, UUID> modelColumns = new HashMap<>();
	private Map<UUID, UUID> rabbitServers = new HashMap<>();
	private Map<UUID, UUID> reportGroups = new HashMap<>();
	private Map<UUID, UUID> reports = new HashMap<>();
	private Map<UUID, UUID> smtps = new HashMap<>();

	public void replaceRole(Role role) {
		if (role == null)
			return;

		role.setId(roles.get(role.getId()));
	}

	public void replaceModel(Model model) {
		if (model == null)
			return;

		model.setId(models.get(model.getId()));
	}

	public void replaceModelColumn(ModelColumn modelColumn) {
		if (modelColumn == null)
			return;

		modelColumn.setId(modelColumns.get(modelColumn.getId()));
	}

	public void replaceRabbitServer(RabbitServer rabbitServer) {
		if (rabbitServer == null)
			return;

		rabbitServer.setId(rabbitServers.get(rabbitServer.getId()));
	}

	public void replaceReportGroup(ReportGroup reportGroup) {
		if (reportGroup == null)
			return;

		reportGroup.setId(reportGroups.get(reportGroup.getId()));
	}

	public void replaceReport(Report report) {
		if (report == null)
			return;

		report.setId(reports.get(report.getId()));
	}

	public void replaceSmtp(Smtp smtp) {
		if (smtp == null)
			return;

		smtp.setId(smtps.get(smtp.getId()));
	}
}
