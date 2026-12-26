package rs.formuvia.export.utils;

import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import org.apache.commons.io.FileUtils;
import org.modelmapper.ModelMapper;
import org.modelmapper.spi.ConditionalConverter;
import org.modelmapper.spi.MappingContext;

import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbConfig;
import jakarta.persistence.Entity;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import rs.formuvia.administration.entity.RabbitServer;
import rs.formuvia.administration.entity.Role;
import rs.formuvia.administration.entity.Smtp;
import rs.formuvia.common.entity.Translation;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.common.service.impl.CommonServiceImpl;
import rs.formuvia.common.service.impl.ExportTableServiceImpl;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.service.impl.SqlQueryWriterServiceImpl;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.export.dto.ChooseRoutineDTO;
import rs.formuvia.model.entity.Model;
import rs.formuvia.model.entity.ModelColumn;
import rs.formuvia.model.entity.ModelColumnCondition;
import rs.formuvia.model.entity.ModelFile;
import rs.formuvia.model.entity.ModelJasper;
import rs.formuvia.model.entity.ModelProcedure;
import rs.formuvia.model.entity.ModelTrigger;
import rs.formuvia.model.utils.DownloadModelFile;
import rs.formuvia.quartz.entity.JobCron;
import rs.formuvia.quartz.entity.JobItem;
import rs.formuvia.report.entity.Report;
import rs.formuvia.report.entity.ReportGroup;
import rs.formuvia.report.entity.ReportParameter;
import rs.formuvia.utils.InitScriptExecute;
import rs.formuvia.utils.StaticData;
import rs.formuvia.utils.StringUtils;

public class CreateExportSchema implements ExecuteQuery<Response> {

	private final List<ChooseRoutineDTO> additionalRoutines;

	public CreateExportSchema(List<ChooseRoutineDTO> additionalRoutines) {
		this.additionalRoutines = additionalRoutines;
	}

	private DatabaseService databaseService = new DatabaseServiceImpl();

	private CommonService commonService = new CommonServiceImpl();
	public static final String PROC_QUERY = "allFuncBodies.sql";
	public static final String FUNCTION_TYPE = "FUNCTION";
	public static final String PROCEDURE_TYPE = "PROCEDURE";
	private final String FILE_EXPORT_PREFIX = "export_";
	private final String EXPORT_TIME_FORMAT = "yyyyMMddHHmmssS";

	@Override
	public Response execute(Connection connection) throws Exception {
		ExportSchema exportSchema = new ExportSchema();
		exportSchema.setExportTime(LocalDateTime.now());
		exportSchema.setSchemaName(InitScriptExecute.findCurrentSchema(databaseService, connection));
		exportSchema.setRoles(this.databaseService.findAll(null, Role.class, connection));

		List<Model> models = this.databaseService.findAll(null, Model.class, connection);
		List<ExportModel> exportModels = new ArrayList<>();
		List<FuncProcDefinition> funcProcDefinitions = this.databaseService.executeNativeQuery(
				commonService.readQueryFromFile(PROC_QUERY), null, FuncProcDefinition.class, connection);
		List<ModelColumn> modelColumns = this.databaseService.findAll(null, ModelColumn.class, connection);
		List<ModelColumnCondition> modelColumnCondition = this.databaseService.findAll(null, ModelColumnCondition.class,
				connection);
		List<ModelJasper> modelJaspers = this.databaseService.findAll(null, ModelJasper.class, connection);
		List<ModelProcedure> modelProcedures = this.databaseService.findAll(null, ModelProcedure.class, connection);
		List<RabbitServer> rabbitServers = this.databaseService.findAll(null, RabbitServer.class, connection);
		List<ModelTrigger> modelTriggers = this.databaseService.findAll(null, ModelTrigger.class, connection);
		List<ReportGroup> reportGroups = this.databaseService.findAll(null, ReportGroup.class, connection);
		List<Report> reports = this.databaseService.findAll(null, Report.class, connection);
		List<ReportParameter> reportParameters = this.databaseService.findAll(null, ReportParameter.class, connection);
		List<Smtp> smtps = this.databaseService.findAll(null, Smtp.class, connection);
		List<JobItem> jobItems = this.databaseService.findAll(null, JobItem.class, connection);
		List<Translation> translations = this.databaseService.findAll(null, Translation.class, connection);

		for (Model model : models.stream().filter(a -> a.getParent() == null).toList()) {
			ExportModel exportModel = customModelMapper().map(model, ExportModel.class);
			exportModels.add(exportModel);
			insertModelChild(exportModels, exportModel, models);
		}
		exportSchema.setModels(exportModels);

		for (ModelColumn modelColumn : modelColumns) {
			ExportModelColumn exportModelColumn = customModelMapper().map(modelColumn, ExportModelColumn.class);
			if (StringUtils.hasText(modelColumn.getChangeValueFunction())) {

				exportModelColumn
						.setFunctionDefition(funcProcDefinitions.stream().filter(a -> a.getType().equals(FUNCTION_TYPE))
								.filter(a -> a.getName().equals(modelColumn.getChangeValueFunction()))
								.map(a -> a.getDefinition()).findFirst()
								.orElseThrow(() -> new CommonException(HttpURLConnection.HTTP_BAD_REQUEST,
										"noFunctionFound", modelColumn.getChangeValueFunction())));

			}
			exportSchema.getModelColumns().add(exportModelColumn);
		}

		exportSchema.setModelColumnConditions(modelColumnCondition.stream()
				.map(a -> customModelMapper().map(a, ExportModelColumnCondition.class)).toList());

		for (ModelJasper modelJasper : modelJaspers) {
			ExportModelJasper exportModelJasper = customModelMapper().map(modelJasper, ExportModelJasper.class);
			File file = DownloadModelFile.createFileFromPath(exportModelJasper.getFile().getPath(),
					exportModelJasper.getFile().getId());
			try {
				exportModelJasper
						.setBase64String(Base64.getEncoder().encodeToString(FileUtils.readFileToByteArray(file)));
			} catch (IOException e) {
				throw new WebApplicationException(e);
			}
			exportSchema.getModelsJaspers().add(exportModelJasper);

		}

		for (ModelProcedure modelProcedure : modelProcedures) {
			ExportModelProcedure exportModelProcedure = customModelMapper().map(modelProcedure,
					ExportModelProcedure.class);
			exportModelProcedure
					.setProcedureDefinition(funcProcDefinitions.stream().filter(a -> a.getType().equals(PROCEDURE_TYPE))
							.filter(a -> a.getName().equals(modelProcedure.getProcedure())).map(a -> a.getDefinition())
							.findFirst().orElseThrow(() -> new CommonException(HttpURLConnection.HTTP_BAD_REQUEST,
									"noProcedureFound", modelProcedure.getProcedure())));
			exportSchema.getModelProcedures().add(exportModelProcedure);
		}
		exportSchema.setRabbitServers(rabbitServers);

		for (ModelTrigger modelTrigger : modelTriggers) {
			ExportModelTrigger exportModelTrigger = customModelMapper().map(modelTrigger, ExportModelTrigger.class);
			exportModelTrigger
					.setFuntionDefinition(funcProcDefinitions.stream().filter(a -> a.getType().equals(FUNCTION_TYPE))
							.filter(a -> a.getName().equals(modelTrigger.getFunctionName())).map(a -> a.getDefinition())
							.findFirst().orElseThrow(() -> new CommonException(HttpURLConnection.HTTP_BAD_REQUEST,
									"noFunctionFound", modelTrigger.getFunctionName())));

			exportSchema.getModelTriggers().add(exportModelTrigger);
		}

		exportSchema.setReportGroups(
				reportGroups.stream().map(a -> customModelMapper().map(a, ExportReportGroup.class)).toList());

		for (Report report : reports) {
			ExportReport exportReport = customModelMapper().map(report, ExportReport.class);

			if (StringUtils.notNull(exportReport.getJasperFile())) {
				File file = DownloadModelFile.createFileFromPath(exportReport.getJasperFile().getPath(),
						exportReport.getJasperFile().getId());
				try {
					exportReport.setBase64File(Base64.getEncoder().encodeToString(FileUtils.readFileToByteArray(file)));
				} catch (IOException e) {
					throw new WebApplicationException(e);
				}
			}

			exportSchema.getReports().add(exportReport);
		}

		exportSchema.setReportParameters(
				reportParameters.stream().map(a -> customModelMapper().map(a, ExportReportParameter.class)).toList());

		exportSchema.setSmtps(smtps);
		exportSchema.setJobItems(jobItems.stream().map(a -> customModelMapper().map(a, ExportJobItem.class)).toList());
		exportSchema.setTranslations(translations);

		for (ChooseRoutineDTO chooseRoutineDTO : this.additionalRoutines) {
			List<String> definitions = funcProcDefinitions.stream()
					.filter(a -> a.getType().equals(chooseRoutineDTO.getType()))
					.filter(a -> a.getName().equals(chooseRoutineDTO.getName())).map(a -> a.getDefinition()).toList();
			if (definitions.isEmpty())
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noFunctionFound",
						chooseRoutineDTO.getName());
			exportSchema.getAdditionalRoutines().addAll(definitions);
		}

		Jsonb jsonb = JsonbBuilder.create(new JsonbConfig().withFormatting(true));
		String jsonText = jsonb.toJson(exportSchema);

		String fileName = FILE_EXPORT_PREFIX
				+ DateTimeFormatter.ofPattern(EXPORT_TIME_FORMAT).format(LocalDateTime.now()) + ".json";

		return ExportTableServiceImpl.createExcelResponse(jsonText.getBytes(StandardCharsets.UTF_8), fileName,
				MediaType.APPLICATION_JSON);
	}

	private void insertModelChild(List<ExportModel> exportModels, ExportModel parent, List<Model> models) {
		for (Model model : models.stream().filter(a -> a.getParent() != null)
				.filter(a -> a.getParent().getId().equals(parent.getId())).toList()) {
			ExportModel exportModel = customModelMapper().map(model, ExportModel.class);
			parent.getChildren().add(exportModel);
			insertModelChild(exportModels, exportModel, models);
		}
	}

	private <D, S> ModelMapper customModelMapper() {
		ModelMapper modelMapper = new ModelMapper();
		modelMapper.getConfiguration().getConverters().add(0, new ConditionalConverter<Object, Object>() {

			@Override
			public Object convert(MappingContext<Object, Object> context) {
				if (context.getSource() == null)
					return null;

				if (!context.getDestinationType().isAnnotationPresent(Entity.class)) {
					return context.getDestination();
				}

				if (context.getSourceType().equals(ModelFile.class) || context.getSourceType().equals(JobCron.class)) {

					return context.getSource();
				}

				try {
					Object result = context.getDestinationType().getConstructor().newInstance();
					Object idField = StaticData.classFields.get(context.getSourceType()).stream()
							.filter(a -> a.getName().equals(SqlQueryWriterServiceImpl.defaultIdColumn)).findFirst()
							.get().get(context.getSource());
					StaticData.classFields.get(context.getDestinationType()).stream()
							.filter(a -> a.getName().equals(SqlQueryWriterServiceImpl.defaultIdColumn)).findFirst()
							.get().set(result, idField);
					return result;
				} catch (Exception e) {
					throw new WebApplicationException(e);
				}
			}

			@Override
			public MatchResult match(Class<?> sourceType, Class<?> destinationType) {
				return destinationType.isAnnotationPresent(Entity.class) ? MatchResult.FULL : MatchResult.NONE;
			}

		});
		return modelMapper;
	}

}
