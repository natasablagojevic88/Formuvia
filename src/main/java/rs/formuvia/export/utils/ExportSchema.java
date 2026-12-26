package rs.formuvia.export.utils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.administration.entity.RabbitServer;
import rs.formuvia.administration.entity.Role;
import rs.formuvia.administration.entity.Smtp;
import rs.formuvia.common.entity.Translation;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ExportSchema {

	private LocalDateTime exportTime;

	private String schemaName;

	private List<Role> roles = new ArrayList<>();

	private List<ExportModel> models = new ArrayList<>();

	private List<ExportModelColumn> modelColumns = new ArrayList<>();

	private List<ExportModelColumnCondition> modelColumnConditions = new ArrayList<>();

	private List<ExportModelJasper> modelsJaspers = new ArrayList<>();

	private List<ExportModelProcedure> modelProcedures = new ArrayList<>();

	private List<RabbitServer> rabbitServers = new ArrayList<>();

	private List<ExportModelTrigger> modelTriggers = new ArrayList<>();

	private List<ExportReportGroup> reportGroups = new ArrayList<>();

	private List<ExportReport> reports = new ArrayList<>();

	private List<ExportReportParameter> reportParameters = new ArrayList<>();

	private List<Smtp> smtps = new ArrayList<>();

	private List<ExportJobItem> jobItems = new ArrayList<>();

	private List<Translation> translations = new ArrayList<>();

	private List<String> additionalRoutines = new ArrayList<>();
}
