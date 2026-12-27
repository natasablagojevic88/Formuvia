package rs.formuvia.database.utils;

import java.sql.Connection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import rs.formuvia.administration.dto.AppUserRoleDTO;
import rs.formuvia.administration.dto.RabbitServerDTO;
import rs.formuvia.administration.dto.RoleDTO;
import rs.formuvia.administration.dto.SmtpDTO;
import rs.formuvia.administration.entity.AppUser;
import rs.formuvia.bpm.dto.BpmGroupDTO;
import rs.formuvia.bpm.dto.BpmGroupUserDTO;
import rs.formuvia.bpm.dto.BpmItemChangeColumnDTO;
import rs.formuvia.bpm.dto.BpmItemDTO;
import rs.formuvia.bpm.dto.BpmItemMailReceiveDTO;
import rs.formuvia.bpm.dto.BpmItemPreviousDTO;
import rs.formuvia.bpm.dto.BpmModelDTO;
import rs.formuvia.common.dto.SystemConfigurationDTO;
import rs.formuvia.common.dto.TranslationDTO;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.model.dto.ModelColumnConditionDTO;
import rs.formuvia.model.dto.ModelColumnDTO;
import rs.formuvia.model.dto.ModelDTO;
import rs.formuvia.model.dto.ModelFileDTO;
import rs.formuvia.model.dto.ModelJasperDTO;
import rs.formuvia.model.dto.ModelProcedureDTO;
import rs.formuvia.model.dto.ModelRabbitDTO;
import rs.formuvia.model.dto.ModelTriggerDTO;
import rs.formuvia.model.service.impl.ModelPreviewServiceImpl;
import rs.formuvia.model.utils.UpdateColumnModel;
import rs.formuvia.quartz.dto.JobItemDTO;
import rs.formuvia.quartz.dto.WebhookDTO;
import rs.formuvia.report.dto.ReportDTO;
import rs.formuvia.report.dto.ReportGroupDTO;
import rs.formuvia.report.dto.ReportParameterDTO;
import rs.formuvia.utils.StaticData;
import rs.formuvia.utils.StringUtils;

public class LoadStaticData implements ExecuteQuery<Void> {

	private DatabaseService databaseService = new DatabaseServiceImpl();

	@Override
	public Void execute(Connection connection) throws Exception {
		StaticData.appUsers = this.databaseService.findAll(null, AppUser.class, connection);
		StaticData.appUserRoles = this.databaseService.findAll(null, AppUserRoleDTO.class, connection);
		StaticData.roles = this.databaseService.findAll(null, RoleDTO.class, connection);
		StaticData.models = this.databaseService.findAll(null, ModelDTO.class, connection);
		StaticData.modelColumns = this.databaseService.findAll(null, ModelColumnDTO.class, connection);
		StaticData.modelFiles = this.databaseService.findAll(null, ModelFileDTO.class, connection);
		StaticData.modelColumnsConditions = this.databaseService.findAll(null, ModelColumnConditionDTO.class,
				connection);
		StaticData.modelProcedures = this.databaseService.findAll(null, ModelProcedureDTO.class, connection);
		StaticData.modelTriggers = this.databaseService.findAll(null, ModelTriggerDTO.class, connection);
		StaticData.modelJaspers = this.databaseService.findAll(null, ModelJasperDTO.class, connection);
		StaticData.reportGroups = this.databaseService.findAll(null, ReportGroupDTO.class, connection);
		StaticData.reports = this.databaseService.findAll(null, ReportDTO.class, connection);
		StaticData.reportParameters = this.databaseService.findAll(null, ReportParameterDTO.class, connection);
		StaticData.smtps = this.databaseService.findAll(null, SmtpDTO.class, connection);
		StaticData.jobItems = this.databaseService.findAll(null, JobItemDTO.class, connection);
		StaticData.webhooks = this.databaseService.findAll(null, WebhookDTO.class, connection);
		StaticData.bpmGroups = this.databaseService.findAll(null, BpmGroupDTO.class, connection);
		StaticData.bpmModels = this.databaseService.findAll(null, BpmModelDTO.class, connection);
		StaticData.bpmModelItems = this.databaseService.findAll(null, BpmItemDTO.class, connection);
		StaticData.bpmPrevious = this.databaseService.findAll(null, BpmItemPreviousDTO.class, connection);
		StaticData.bpmItemMaisReceives = this.databaseService.findAll(null, BpmItemMailReceiveDTO.class, connection);
		StaticData.bpmItemsChangeColumns = this.databaseService.findAll(null, BpmItemChangeColumnDTO.class, connection);
		StaticData.bpmGroupUsers = this.databaseService.findAll(null, BpmGroupUserDTO.class, connection);
		StaticData.rabbitmqs = this.databaseService.findAll(null, RabbitServerDTO.class, connection);
		StaticData.rabbitmqModels = this.databaseService.findAll(null, ModelRabbitDTO.class, connection);
		StaticData.systemConfigurations = this.databaseService.findAll(null, SystemConfigurationDTO.class, connection);

		List<TranslationDTO> listTranslation = this.databaseService.findAll(null, TranslationDTO.class, connection);
		Map<String, TranslationDTO> mapTranslation = new ConcurrentHashMap<>();
		listTranslation.forEach(a -> mapTranslation.putIfAbsent(a.getCode(), a));
		StaticData.translation = listTranslation;
		StaticData.mapTranslation = mapTranslation;

		Set<UUID> columnsWithCodebook = columnWithCodebook();
		for (UUID modelId : columnsWithCodebook) {
			loadStaticDataCodebookModel(modelId, connection);
		}

		return null;
	}

	public static Set<UUID> columnWithCodebook() {
		return StaticData.modelColumns.stream().filter(a -> StringUtils.notNull(a.getCodebookId()))
				.map(a -> a.getCodebookId()).collect(Collectors.toSet());
	}

	public static void loadStaticDataCodebookModel(UUID modelId, Connection connection) {
		ModelDTO model = ModelPreviewServiceImpl.findModel(modelId);
		List<ModelColumnDTO> columns = findColumnsByModelIdWithDesc(modelId);
		UpdateColumnModel.loadModelStaticList(model, columns, connection);
	}

	public static List<ModelColumnDTO> findColumnsByModelId(UUID modelId) {
		List<ModelColumnDTO> columns = StaticData.modelColumns.stream().filter(a -> a.getModelId().equals(modelId))
				.sorted(Comparator.comparing(ModelColumnDTO::getRowIndex)
						.thenComparing(Comparator.comparing(ModelColumnDTO::getColumnIndex)))
				.collect(Collectors.toList());
		return columns;
	}

	public static List<ModelColumnDTO> findColumnsByModelIdWithDesc(UUID modelId) {
		List<ModelColumnDTO> columns = StaticData.modelColumns.stream().filter(a -> a.getModelId().equals(modelId))
				.filter(a -> a.getInDescriptionForCodebook())
				.sorted(Comparator.comparing(ModelColumnDTO::getRowIndex)
						.thenComparing(Comparator.comparing(ModelColumnDTO::getColumnIndex)))
				.collect(Collectors.toList());
		return columns;
	}

}
