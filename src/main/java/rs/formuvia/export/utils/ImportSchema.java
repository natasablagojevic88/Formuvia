package rs.formuvia.export.utils;

import java.io.File;
import java.io.FileInputStream;
import java.net.HttpURLConnection;
import java.sql.Connection;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.modelmapper.ModelMapper;

import jakarta.servlet.http.HttpServletRequest;
import rs.formuvia.administration.entity.RabbitServer;
import rs.formuvia.administration.entity.Role;
import rs.formuvia.administration.entity.Smtp;
import rs.formuvia.common.dto.FileUploadDTO;
import rs.formuvia.common.entity.FileUpload;
import rs.formuvia.common.entity.Translation;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.common.service.impl.CommonServiceImpl;
import rs.formuvia.common.service.impl.FileUploadServiceImpl;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.ImportSchemaException;
import rs.formuvia.model.dto.ModelColumnConditionDTO;
import rs.formuvia.model.dto.ModelColumnDTO;
import rs.formuvia.model.dto.ModelColumnExtendedDTO;
import rs.formuvia.model.dto.ModelDTO;
import rs.formuvia.model.dto.ModelJasperDTO;
import rs.formuvia.model.dto.ModelProcedureDTO;
import rs.formuvia.model.dto.ModelTriggerDTO;
import rs.formuvia.model.entity.Model;
import rs.formuvia.model.utils.UpdateColumnModel;
import rs.formuvia.model.utils.UpdateModel;
import rs.formuvia.model.utils.UpdateModelColumnCondition;
import rs.formuvia.model.utils.UpdateModelJasper;
import rs.formuvia.model.utils.UpdateModelProcedure;
import rs.formuvia.model.utils.UpdateModelTrigger;
import rs.formuvia.model.utils.UpdateObject;
import rs.formuvia.quartz.dto.JobItemDTO;
import rs.formuvia.quartz.utils.JobItemUpdate;
import rs.formuvia.report.dto.ReportDTO;
import rs.formuvia.report.dto.ReportGroupDTO;
import rs.formuvia.report.dto.ReportParameterDTO;
import rs.formuvia.report.utils.UpdateReport;
import rs.formuvia.report.utils.UpdateReportGroup;
import rs.formuvia.report.utils.UpdateReportParameter;
import rs.formuvia.utils.CustomDefaultExceptionMapper;
import rs.formuvia.utils.ErrorDetail;
import rs.formuvia.utils.InitScriptExecute;
import rs.formuvia.utils.StaticData;
import rs.formuvia.utils.StringUtils;

public class ImportSchema implements ExecuteQuery<Void> {

	private final HttpServletRequest httpServletRequest;
	private final UUID fileUploadId;

	private DatabaseService databaseService = new DatabaseServiceImpl();
	private CommonService commonService;
	private ModelMapper modelMapper = new ModelMapper();

	private final String EXECUTE_LOCAL_CHECK_FUNCTION = "SET LOCAL check_function_bodies = off";

	public ImportSchema(HttpServletRequest httpServletRequest, UUID fileUploadId) {
		this.httpServletRequest = httpServletRequest;
		this.fileUploadId = fileUploadId;
		this.commonService = new CommonServiceImpl(this.httpServletRequest);
	}

	@Override
	public Void execute(Connection connection) throws Exception {
		databaseService.executeUpdateQuery(EXECUTE_LOCAL_CHECK_FUNCTION, null, connection);
		FileUpload fileUpload = this.databaseService.findById(fileUploadId, FileUpload.class, connection);
		File jsonFile = UpdateObject.createUploadFile(fileUpload, commonService);
		ExportSchema exportSchema = StaticData.JSONB.fromJson(new FileInputStream(jsonFile), ExportSchema.class);

		if (!exportSchema.getSchemaName().equals(InitScriptExecute.findCurrentSchema(databaseService, connection)))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "importWrongSchema",
					exportSchema.getSchemaName());

		if (this.databaseService.exists(new DatabaseParameter(), Model.class, connection))
			throw new CommonException(400, "importDatabaseNotEmpty", null);

		ImportSchemaMapper importSchemaMapper = new ImportSchemaMapper();
		createRoles(exportSchema, importSchemaMapper, connection);
		replaceModelRole(exportSchema.getModels(), importSchemaMapper);
		replaceOtherRole(exportSchema, importSchemaMapper);
		addModel(exportSchema.getModels(), importSchemaMapper, connection);
		replaceModel(exportSchema, importSchemaMapper);
		addAdditionalRoutine(exportSchema.getAdditionalRoutines(), connection);
		addColumn(exportSchema.getModelColumns(), importSchemaMapper, connection);
		replaceModelColumn(exportSchema, importSchemaMapper);
		addColumnCondition(exportSchema.getModelColumnConditions(), connection);
		addColumnJasper(exportSchema.getModelsJaspers(), connection);
		addModelProcedure(exportSchema.getModelProcedures(), connection);
		addRabbitServers(exportSchema.getRabbitServers(), importSchemaMapper, connection);
		replaceRabbitServer(exportSchema, importSchemaMapper);
		addModelTrigger(exportSchema.getModelTriggers(), connection);
		addReportGroups(exportSchema.getReportGroups(), importSchemaMapper, connection);
		replaceReportGroup(exportSchema, importSchemaMapper);
		addReports(exportSchema.getReports(), importSchemaMapper, connection);
		replaceReports(exportSchema, importSchemaMapper);
		addReportsParameter(exportSchema.getReportParameters(), connection);
		addSmtp(exportSchema.getSmtps(), importSchemaMapper, connection);
		replaceSmtp(exportSchema, importSchemaMapper);
		addTranslation(exportSchema.getTranslations(), connection);
		addJobs(exportSchema.getJobItems(), connection);

		jsonFile.delete();
		this.databaseService.delete(fileUpload, connection);

		return null;
	}

	private void createRoles(ExportSchema exportSchema, ImportSchemaMapper importSchemaMapper, Connection connection) {
		String code = null;
		List<Role> roles = this.databaseService.findAll(null, Role.class, connection);
		try {
			for (Role role : exportSchema.getRoles()) {
				if (roles.stream().filter(a -> a.getCode().equals(role.getCode())).count() > 0) {
					importSchemaMapper.getRoles().put(role.getId(),
							roles.stream().filter(a -> a.getCode().equals(role.getCode())).findFirst().get().getId());
					continue;
				}
				code = role.getCode();
				UUID oldId = role.getId();
				role.setId(null);
				Role insertRole = this.databaseService.save(role, connection);
				importSchemaMapper.getRoles().put(oldId, insertRole.getId());
			}
		} catch (Exception e) {
			throwImportSchemaException("roles", code, e);
		}
	}

	private void replaceModelRole(List<ExportModel> exportModels, ImportSchemaMapper importSchemaMapper) {
		exportModels.forEach(a -> {
			importSchemaMapper.replaceRole(a.getAddRole());
			importSchemaMapper.replaceRole(a.getPreviewRole());
			importSchemaMapper.replaceRole(a.getUpdateRole());
			importSchemaMapper.replaceRole(a.getDeleteRole());

			replaceModelRole(a.getChildren(), importSchemaMapper);
		});
	}

	private void replaceOtherRole(ExportSchema exportSchema, ImportSchemaMapper importSchemaMapper) {
		exportSchema.getReportGroups().forEach(a -> importSchemaMapper.replaceRole(a.getRole()));
		exportSchema.getJobItems().forEach(a -> importSchemaMapper.replaceRole(a.getRole()));
	}

	private void addModel(List<ExportModel> models, ImportSchemaMapper importSchemaMapper, Connection connection) {
		String code = null;
		try {
			for (ExportModel model : models) {
				code = StringUtils.hasText(model.getCode()) ? model.getCode() : model.getName();
				UUID oldID = model.getId();
				model.setId(null);

				if (StringUtils.notNull(model.getParent()))
					importSchemaMapper.replaceModel(model.getParent());

				UpdateModel updateModel = new UpdateModel(this.modelMapper.map(model, ModelDTO.class));
				ModelDTO modelDTO = this.databaseService.executeQuery(updateModel, connection);
				importSchemaMapper.getModels().put(oldID, modelDTO.getId());
				addModel(model.getChildren(), importSchemaMapper, connection);
			}
		} catch (Exception e) {
			if (e instanceof ImportSchemaException) {
				throw e;

			} else {
				throwImportSchemaException("models", code, e);
			}

		}
	}

	private void replaceModel(ExportSchema exportSchema, ImportSchemaMapper importSchemaMapper) {
		exportSchema.getModelColumns().stream().forEach(a -> importSchemaMapper.replaceModel(a.getModel()));
		exportSchema.getModelColumns().stream().filter(a -> StringUtils.notNull(a.getCodebook())).forEach(a -> {
			importSchemaMapper.replaceModel(a.getCodebook());
		});
		exportSchema.getModelsJaspers().forEach(a -> importSchemaMapper.replaceModel(a.getModel()));
		exportSchema.getModelProcedures().forEach(a -> importSchemaMapper.replaceModel(a.getModel()));
		exportSchema.getModelTriggers().forEach(a -> importSchemaMapper.replaceModel(a.getModel()));
		exportSchema.getJobItems().forEach(a -> importSchemaMapper.replaceModel(a.getModel()));

	}

	private void addColumn(List<ExportModelColumn> modelColumns, ImportSchemaMapper importSchemaMapper,
			Connection connection) {
		String code = null;
		try {
			for (ExportModelColumn modelColumn : modelColumns) {
				code = modelColumn.getCode();

				if (StringUtils.hasText(modelColumn.getFunctionDefition()))
					this.databaseService.executeUpdateQuery(modelColumn.getFunctionDefition(), null, connection);

				UUID oldId = modelColumn.getId();
				modelColumn.setId(null);
				UpdateColumnModel updateColumnModel = new UpdateColumnModel(
						this.modelMapper.map(modelColumn, ModelColumnDTO.class), false);
				ModelColumnExtendedDTO newColumn = this.databaseService.executeQuery(updateColumnModel, connection);
				importSchemaMapper.getModelColumns().put(oldId, newColumn.getId());

			}
		} catch (Exception e) {
			throwImportSchemaException("modelColumns", code, e);
		}

	}

	private void replaceModelColumn(ExportSchema exportSchema, ImportSchemaMapper importSchemaMapper) {
		exportSchema.getModelColumnConditions().forEach(a -> importSchemaMapper.replaceModelColumn(a.getModelColumn()));
		exportSchema.getModelColumnConditions()
				.forEach(a -> importSchemaMapper.replaceModelColumn(a.getConditionColumn()));

	}

	private void addColumnCondition(List<ExportModelColumnCondition> modelColumnConditions, Connection connection) {
		String code = null;
		try {
			for (ExportModelColumnCondition modelColumnCondition : modelColumnConditions) {
				code = modelColumnCondition.getModelColumn().toString();

				modelColumnCondition.setId(null);
				UpdateModelColumnCondition updateModelColumnCondition = new UpdateModelColumnCondition(
						this.modelMapper.map(modelColumnCondition, ModelColumnConditionDTO.class));
				this.databaseService.executeQuery(updateModelColumnCondition, connection);

			}
		} catch (Exception e) {
			throwImportSchemaException("modelColumnConditions", code, e);
		}

	}

	private void addColumnJasper(List<ExportModelJasper> modelsJaspers, Connection connection) {
		String code = null;
		try {
			for (ExportModelJasper modelJasper : modelsJaspers) {
				code = modelJasper.getName();

				byte[] jasperBytes = Base64.getDecoder().decode(modelJasper.getBase64String());

				FileUpload fileUpload = FileUploadServiceImpl.createFileUpload(null, jasperBytes, commonService);
				fileUpload = this.databaseService.save(fileUpload, connection);

				modelJasper.setId(null);
				ModelJasperDTO modelJasperDTO = this.modelMapper.map(modelJasper, ModelJasperDTO.class);
				FileUploadDTO fileUploadDTO = new FileUploadDTO();
				fileUploadDTO.setId(fileUpload.getId());
				fileUploadDTO.setFileName(modelJasper.getFile().getFileName());
				modelJasperDTO.setFileUpload(fileUploadDTO);
				modelJasperDTO.setFileId(null);

				UpdateModelJasper updateModelJasper = new UpdateModelJasper(httpServletRequest, modelJasperDTO);
				this.databaseService.executeQuery(updateModelJasper, connection);
			}
		} catch (Exception e) {
			throwImportSchemaException("modelsJaspers", code, e);
		}
	}

	private void addModelProcedure(List<ExportModelProcedure> modelProcedures, Connection connection) {
		String code = null;
		try {
			for (ExportModelProcedure modelProcedure : modelProcedures) {
				code = modelProcedure.getName();

				if (StringUtils.hasText(modelProcedure.getProcedureDefinition()))
					this.databaseService.executeUpdateQuery(modelProcedure.getProcedureDefinition(), null, connection);

				modelProcedure.setId(null);
				UpdateModelProcedure updateModelProcedure = new UpdateModelProcedure(
						this.modelMapper.map(modelProcedure, ModelProcedureDTO.class));
				this.databaseService.executeQuery(updateModelProcedure, connection);

			}
		} catch (Exception e) {
			throwImportSchemaException("modelProcedures", code, e);
		}

	}

	private void addRabbitServers(List<RabbitServer> rabbitServers, ImportSchemaMapper importSchemaMapper,
			Connection connection) {
		String code = null;
		try {
			for (RabbitServer rabbitServer : rabbitServers) {
				code = rabbitServer.getName();

				UUID oldId = rabbitServer.getId();
				rabbitServer.setId(null);
				rabbitServer = this.databaseService.save(rabbitServer, connection);
				importSchemaMapper.getRabbitServers().put(oldId, rabbitServer.getId());

			}
		} catch (Exception e) {
			throwImportSchemaException("rabbitServers", code, e);
		}

	}

	private void replaceRabbitServer(ExportSchema exportSchema, ImportSchemaMapper importSchemaMapper) {
		exportSchema.getJobItems().forEach(a -> importSchemaMapper.replaceRabbitServer(a.getRabbitServer()));

	}

	private void addModelTrigger(List<ExportModelTrigger> modelTriggers, Connection connection) {
		String code = null;
		try {
			for (ExportModelTrigger modelTrigger : modelTriggers) {
				code = modelTrigger.getName();

				if (StringUtils.hasText(modelTrigger.getFuntionDefinition()))
					this.databaseService.executeUpdateQuery(modelTrigger.getFuntionDefinition(), null, connection);

				modelTrigger.setId(null);
				UpdateModelTrigger updateModelTrigger = new UpdateModelTrigger(httpServletRequest,
						this.modelMapper.map(modelTrigger, ModelTriggerDTO.class));
				this.databaseService.executeQuery(updateModelTrigger, connection);

			}
		} catch (Exception e) {
			throwImportSchemaException("modelTriggers", code, e);
		}

	}

	private void addReportGroups(List<ExportReportGroup> reportGroups, ImportSchemaMapper importSchemaMapper,
			Connection connection) {
		String code = null;
		try {
			for (ExportReportGroup reportGroup : reportGroups) {
				code = reportGroup.getName();

				UUID oldId = reportGroup.getId();
				reportGroup.setId(null);
				UpdateReportGroup updateReportGroup = new UpdateReportGroup(
						this.modelMapper.map(reportGroup, ReportGroupDTO.class));
				ReportGroupDTO reportGroupDTO = this.databaseService.executeQuery(updateReportGroup, connection);
				importSchemaMapper.getReportGroups().put(oldId, reportGroupDTO.getId());

			}
		} catch (Exception e) {
			throwImportSchemaException("reportGroups", code, e);
		}

	}

	private void replaceReportGroup(ExportSchema exportSchema, ImportSchemaMapper importSchemaMapper) {
		exportSchema.getReports().forEach(a -> importSchemaMapper.replaceReportGroup(a.getReportGroup()));

	}

	private void addReports(List<ExportReport> reports, ImportSchemaMapper importSchemaMapper, Connection connection) {
		String code = null;
		try {
			for (ExportReport report : reports) {
				code = report.getName();

				UUID oldId = report.getId();
				report.setId(null);
				FileUploadDTO fileUploadDTO = null;
				if (StringUtils.hasText(report.getBase64File())) {
					FileUpload fileUpload = FileUploadServiceImpl.createFileUpload(null,
							Base64.getDecoder().decode(report.getBase64File()), commonService);
					fileUpload = this.databaseService.save(fileUpload, connection);
					fileUploadDTO = new FileUploadDTO();
					fileUploadDTO.setId(fileUpload.getId());
					fileUploadDTO.setFileName(report.getJasperFile().getFileName());
				}
				report.setJasperFile(null);
				ReportDTO reportDTO = this.modelMapper.map(report, ReportDTO.class);
				reportDTO.setFileUpload(fileUploadDTO);
				UpdateReport updateReport = new UpdateReport(httpServletRequest, reportDTO);
				reportDTO = this.databaseService.executeQuery(updateReport, connection);
				importSchemaMapper.getReports().put(oldId, reportDTO.getId());

			}
		} catch (Exception e) {
			throwImportSchemaException("reports", code, e);
		}

	}

	private void replaceReports(ExportSchema exportSchema, ImportSchemaMapper importSchemaMapper) {
		exportSchema.getReportParameters().forEach(a -> importSchemaMapper.replaceReport(a.getReport()));
		exportSchema.getJobItems().forEach(a -> importSchemaMapper.replaceReport(a.getReport()));

	}

	private void addReportsParameter(List<ExportReportParameter> reportParameters, Connection connection) {
		String code = null;
		try {
			for (ExportReportParameter reportParameter : reportParameters) {
				code = reportParameter.getName();

				reportParameter.setId(null);
				UpdateReportParameter updateReportParameter = new UpdateReportParameter(
						this.modelMapper.map(reportParameter, ReportParameterDTO.class));
				this.databaseService.executeQuery(updateReportParameter, connection);

			}
		} catch (Exception e) {
			throwImportSchemaException("reportParameters", code, e);
		}

	}

	private void addSmtp(List<Smtp> smtps, ImportSchemaMapper importSchemaMapper, Connection connection) {
		String code = null;
		try {
			for (Smtp smtp : smtps) {
				code = smtp.getName();

				UUID oldId = smtp.getId();

				smtp.setId(null);
				smtp = this.databaseService.save(smtp, connection);

				importSchemaMapper.getSmtps().put(oldId, smtp.getId());

			}
		} catch (Exception e) {
			throwImportSchemaException("smtps", code, e);
		}

	}

	private void replaceSmtp(ExportSchema exportSchema, ImportSchemaMapper importSchemaMapper) {
		exportSchema.getJobItems().forEach(a -> importSchemaMapper.replaceSmtp(a.getSmtp()));

	}

	private void addJobs(List<ExportJobItem> jobItems, Connection connection) {
		String code = null;
		try {
			for (ExportJobItem jobItem : jobItems) {
				code = jobItem.getName();

				JobItemDTO jobItemDTO = this.modelMapper.map(jobItem, JobItemDTO.class);
				jobItemDTO.setJobCronId(null);
				jobItemDTO.setId(null);
				JobItemUpdate jobItemUpdate = new JobItemUpdate(jobItemDTO, StringUtils.notNull(jobItem.getReport()),
						StringUtils.notNull(jobItem.getModel()));
				this.databaseService.executeQuery(jobItemUpdate, connection);

			}
		} catch (Exception e) {
			throwImportSchemaException("jobItems", code, e);
		}

	}

	private void addTranslation(List<Translation> translations, Connection connection) {
		String code = null;
		try {
			for (Translation translation : translations) {
				code = translation.getCode();

				translation.setId(null);
				this.databaseService.save(translation, connection);

			}
		} catch (Exception e) {
			throwImportSchemaException("translations", code, e);
		}

	}

	private void addAdditionalRoutine(List<String> additionalRoutines, Connection connection) {
		String code = null;
		try {
			for (String additionalRoutine : additionalRoutines) {
				code = additionalRoutine;

				this.databaseService.executeUpdateQuery(additionalRoutine, null, connection);

			}
		} catch (Exception e) {
			throwImportSchemaException("additionalRoutines", code, e);
		}

	}

	private void throwImportSchemaException(String part, String code, Exception exception) {
		CustomDefaultExceptionMapper customDefaultExceptionMapper = new CustomDefaultExceptionMapper();
		ErrorDetail errorDetail = (ErrorDetail) customDefaultExceptionMapper.toResponse(exception).getEntity();
		ImportSchemaException importSchemaException = new ImportSchemaException(part, code, errorDetail.getMessage());
		throw importSchemaException;

	}

}
