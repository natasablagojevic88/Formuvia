package rs.formuvia.database.utils;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotNull;
import rs.formuvia.common.dto.ComboboxDTO;
import rs.formuvia.common.service.ResourceBundleService;
import rs.formuvia.common.service.impl.ResourceBundleServiceImpl;
import rs.formuvia.database.annotations.ComboboxList;
import rs.formuvia.database.annotations.EntityClass;
import rs.formuvia.database.annotations.HideInTable;
import rs.formuvia.database.annotations.NotEditableInTable;
import rs.formuvia.database.annotations.NumberOfDecimal;
import rs.formuvia.database.annotations.SkipColumn;
import rs.formuvia.database.enums.ColumnType;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.SqlQueryWriterService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.service.impl.SqlQueryWriterServiceImpl;
import rs.formuvia.utils.DatabaseListen;
import rs.formuvia.utils.StaticData;
import rs.formuvia.utils.StringUtils;

public class CreateDatabaseTable<C> implements ExecuteQuery<DatabaseTable<C>> {

	private final DatabaseParameter databaseParameter;
	private final Class<C> resultClass;
	private final HttpServletRequest httpServletRequest;

	private final String SUFIX_TITLE_NAME = ".title";

	private final Integer DEFAULT_BIGDECIMAL_LENGHT = 2;

	private final DatabaseService databaseService = new DatabaseServiceImpl();
	private final SqlQueryWriterService sqlQueryWriterService = new SqlQueryWriterServiceImpl();
	private final ResourceBundleService resourceBundleService;

	public CreateDatabaseTable(DatabaseParameter databaseParameter, Class<C> resultClass,
			HttpServletRequest httpServletRequest) {
		this.databaseParameter = databaseParameter;
		this.resultClass = resultClass;
		this.httpServletRequest = httpServletRequest;
		resourceBundleService = new ResourceBundleServiceImpl(this.httpServletRequest);
	}

	@Override
	public DatabaseTable<C> execute(Connection connection) throws Exception {

		List<C> list = this.databaseService.findAll(databaseParameter, resultClass, connection);
		DatabaseTable<C> databaseTable = new DatabaseTable<>();
		databaseTable.setName(this.resourceBundleService.getText(resultClass.getSimpleName() + SUFIX_TITLE_NAME));
		databaseTable.setClassName(resultClass.getSimpleName());
		if (StringUtils.hasText(resultClass.getAnnotation(EntityClass.class).saveUrl()))
			databaseTable.setSaveUrl(resultClass.getAnnotation(EntityClass.class).saveUrl());
		addColumn(databaseTable);
		databaseTable.setList(list);
		QueryTableInfo queryTableInfo = GenerateQueryFromDTO.createQueryTableInfo(this.resultClass);
		String totalQuery = sqlQueryWriterService.createTotalQuery(queryTableInfo, databaseParameter, null);
		Map<Integer, Object> parameters = sqlQueryWriterService.createParameters(databaseParameter.getFilters());
		Long total = this.databaseService.executeNativeQuery(totalQuery, parameters, Long.class, connection).getFirst();
		databaseTable.setTotal(total);

		databaseTable.setNumberOfPages(numberOfPages(total, databaseParameter.getPageSize()));
		return databaseTable;
	}

	public static Integer numberOfPages(Long total, Integer pageSize) {
		Long numberOfPages = 0L;
		if (total != 0) {
			numberOfPages = total / pageSize;

			if (total % pageSize != 0)
				numberOfPages = numberOfPages + 1;

		}
		return numberOfPages.intValue();
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private void addColumn(DatabaseTable<C> databaseTable) {
		List<Field> fields = StaticData.classFields.get(this.resultClass).stream().collect(Collectors.toList());

		for (Field field : fields) {
			DatabaseColumn databaseColumn = new DatabaseColumn();
			databaseColumn.setFieldName(field.getName());
			databaseColumn.setDescription(
					this.resourceBundleService.getText(this.resultClass.getSimpleName() + "." + field.getName()));
			ColumnType columnType = ExecuteNativeQueryImpl.findColumnType(field.getType());
			if (columnType == null) {
				columnType = ColumnType.STRING;

				if (field.getType().isEnum()) {
					Class<? extends Enum> enumClass = (Class<? extends Enum>) field.getType();

					for (Enum enumValue : enumClass.getEnumConstants()) {
						databaseColumn.getListOfValues()
								.add(new ComboboxDTO(enumValue.name(), this.resourceBundleService
										.getText(enumClass.getSimpleName() + "." + enumValue.name())));
					}

				}
			}

			if (field.isAnnotationPresent(ComboboxList.class)) {
				databaseColumn.setListOfValues(createListOfValue(field.getAnnotation(ComboboxList.class).value()));
			}

			databaseColumn.setColumnType(columnType);

			if (columnType.equals(ColumnType.BIGDECIMAL))
				if (field.isAnnotationPresent(NumberOfDecimal.class))
					databaseColumn.setLength(field.getAnnotation(NumberOfDecimal.class).value());
				else
					databaseColumn.setLength(DEFAULT_BIGDECIMAL_LENGHT);
			else
				databaseColumn.setLength(DEFAULT_BIGDECIMAL_LENGHT);

			if (field.isAnnotationPresent(NotEditableInTable.class)) {
				databaseColumn.setEditable(false);
			}

			if (field.isAnnotationPresent(NotNull.class)) {
				databaseColumn.setRequired(true);
			}

			if (!field.isAnnotationPresent(HideInTable.class)) {
				databaseTable.getColumn().add(databaseColumn);
			}
			if (!field.isAnnotationPresent(SkipColumn.class)) {
				databaseTable.getAllColumns().add(databaseColumn);
			}

		}
	}

	private List<ComboboxDTO> createListOfValue(DatabaseListen databaseListen) {
		switch (databaseListen) {
		case listen_appuser:
			return StaticData.appUsers.stream()
					.map(a -> new ComboboxDTO(a.getId(), a.getUsername() + " - " + a.getName() + " " + a.getSurname()))
					.collect(Collectors.toList());
		case listen_model:
			return StaticData.models.stream().map(a -> new ComboboxDTO(a.getId(), a.getName()))
					.collect(Collectors.toList());
		case listen_role:
			return StaticData.roles.stream().map(a -> new ComboboxDTO(a.getId(), a.getCode()))
					.collect(Collectors.toList());
		case listen_appuser_role:
			break;
		case listen_model_column:
			return StaticData.modelColumns.stream().map(a -> new ComboboxDTO(a.getId(), a.getName()))
					.collect(Collectors.toList());
		case listen_model_file:
			return StaticData.modelFiles.stream().map(a -> new ComboboxDTO(a.getId(), a.getFileName())).toList();
		case listen_model_column_condition:
			return StaticData.modelColumnsConditions.stream()
					.map(a -> new ComboboxDTO(a.getId(), a.getConditionColumnName())).toList();
		case listen_model_procedure:
			return StaticData.modelProcedures.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_model_trigger:
			return StaticData.modelTriggers.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_model_jasper:
			return StaticData.modelJaspers.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_report:
			return StaticData.reports.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_report_group:
			return StaticData.reportGroups.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_report_parameter:
			return StaticData.reportParameters.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_job_item:
			return StaticData.jobItems.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_smtp:
			return StaticData.smtps.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_webhook:
			return StaticData.webhooks.stream().map(a -> new ComboboxDTO(a.getId(), a.getBearerToken())).toList();
		case listen_bpm_group:
			return StaticData.bpmGroups.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_bpm_group_user:
			return StaticData.bpmGroupUsers.stream().map(a -> new ComboboxDTO(a.getId(), a.getAppUserId().toString()))
					.toList();
		case listen_bpm_item:
			return StaticData.bpmModelItems.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_bpm_item_change_column:
			return StaticData.bpmItemsChangeColumns.stream()
					.map(a -> new ComboboxDTO(a.getId(), a.getBpmItemId().toString())).toList();
		case listen_bpm_item_mail_receive:
			return StaticData.bpmItemMaisReceives.stream()
					.map(a -> new ComboboxDTO(a.getId(), a.getAppUserId().toString())).toList();
		case listen_bpm_item_previous:
			return StaticData.bpmPrevious.stream().map(a -> new ComboboxDTO(a.getId(), a.getItemId().toString()))
					.toList();
		case listen_bpm_model:
			return StaticData.bpmModels.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_rabbit_server:
			return StaticData.rabbitmqs.stream().map(a -> new ComboboxDTO(a.getId(), a.getName())).toList();
		case listen_model_rabbit:
			return StaticData.rabbitmqModels.stream()
					.map(a -> new ComboboxDTO(a.getId(), a.getModelName() + " - " + a.getRabbitServerName())).toList();
		case listen_translation:
			return StaticData.translation.stream().map(a -> new ComboboxDTO(a.getId(), a.getCode())).toList();
		case listen_system_configuration:
			return StaticData.systemConfigurations.stream().map(a -> new ComboboxDTO(a.getId(), a.getId().toString()))
					.toList();

		}

		return new ArrayList<>();
	}
}
