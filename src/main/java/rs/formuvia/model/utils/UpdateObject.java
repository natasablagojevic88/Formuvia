package rs.formuvia.model.utils;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.tika.Tika;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.WebApplicationException;
import rs.formuvia.bpm.utils.ExecuteProcess;
import rs.formuvia.common.dto.FileUploadDTO;
import rs.formuvia.common.entity.FileUpload;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.common.service.ResourceBundleService;
import rs.formuvia.common.service.impl.CommonServiceImpl;
import rs.formuvia.common.service.impl.FileUploadServiceImpl;
import rs.formuvia.common.service.impl.ResourceBundleServiceImpl;
import rs.formuvia.database.enums.ColumnType;
import rs.formuvia.database.enums.Direction;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.SqlQueryWriterService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.service.impl.SqlQueryWriterServiceImpl;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.database.utils.LoadStaticData;
import rs.formuvia.database.utils.QueryDatabaseOrder;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.model.dto.ModelColumnConditionDTO;
import rs.formuvia.model.dto.ModelColumnDTO;
import rs.formuvia.model.dto.ModelDTO;
import rs.formuvia.model.dto.ModelFileVersionDTO;
import rs.formuvia.model.entity.ModelFile;
import rs.formuvia.model.entity.ModelFileVersion;
import rs.formuvia.model.enums.ModelColumnConditionType;
import rs.formuvia.model.enums.ModelType;
import rs.formuvia.model.service.impl.ModelPreviewServiceImpl;
import rs.formuvia.utils.StaticData;
import rs.formuvia.utils.StringUtils;

public class UpdateObject implements ExecuteQuery<LinkedHashMap<String, Object>> {
	private final HttpServletRequest httpServletRequest;
	private LinkedHashMap<String, Object> object;
	private final UUID modelId;
	private final Boolean checkRole;
	private final Boolean fromProcess;
	private final static String MODEL_CODE_REPLACE = "#MODEL_CODE#";
	private final static String CHECK_PARENT_PROCESS_QUERY = "select " + UpdateModel.PARENT_COLUMN_NAME
			+ " from #MODEL_CODE# where id = ?";
	private static final String CHILD_ROWS_QUERY = "select id from %s where parent = ANY(?)";
	private static final String CHILD_PROCESS_QUERY = "findChildProcess.sql";

	private SqlQueryWriterService sqlQueryWriterService = new SqlQueryWriterServiceImpl();
	private CommonService commonService;
	private static DatabaseService databaseService = new DatabaseServiceImpl();
	private ResourceBundleService resourceBundleService;
	private static Tika tika = new Tika();

	public UpdateObject(HttpServletRequest httpServletRequest, LinkedHashMap<String, Object> object, UUID modelId,
			Boolean checkRole, Boolean fromProcess) {
		this.httpServletRequest = httpServletRequest;
		this.object = object;
		this.modelId = modelId;
		this.fromProcess = fromProcess;
		this.commonService = new CommonServiceImpl(this.httpServletRequest);
		this.resourceBundleService = new ResourceBundleServiceImpl(this.httpServletRequest);
		this.checkRole = checkRole;
	}

	@Override
	public LinkedHashMap<String, Object> execute(Connection connection) throws Exception {
		ModelDTO modelDTO = ModelPreviewServiceImpl.findModel(modelId);
		List<ModelColumnDTO> columns = findColumns(modelDTO);
		checkObject(columns, object, resourceBundleService, connection);
		Boolean insert = true;

		if (StringUtils.notNull(object.get(SqlQueryWriterServiceImpl.defaultIdColumn))) {
			insert = false;
			LinkedHashMap<String, Object> current = CreateForm.findObjectById(
					UUID.fromString(object.get(SqlQueryWriterServiceImpl.defaultIdColumn).toString()), modelDTO,
					connection, this.resourceBundleService);
			if (StringUtils.notNull(current.get(UpdateModel.PARENT_COLUMN_NAME))) {
				object.put(UpdateModel.PARENT_COLUMN_NAME, current.get(UpdateModel.PARENT_COLUMN_NAME));
			}
		}
		transformValues(modelDTO, object, columns, connection);
		checkConditions(object, columns, connection);

		UUID dataId = insert ? null : (UUID) object.get(SqlQueryWriterServiceImpl.defaultIdColumn);

		if ((!fromProcess)
				&& processRunningWithParents(modelDTO.getId(), dataId, findParentIdFromBody(object), connection))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "processIsRunningCantChangeItem", null);
		String query = null;
		if (insert) {

			if (checkRole)
				commonService.checkRole(modelDTO.getAddRoleCode());

			query = sqlQueryWriterService.insertQuery(columnsToArray(columns), modelDTO.getCode());
		} else {
			if (checkRole)
				commonService.checkRole(modelDTO.getUpdateRoleCode());

			query = sqlQueryWriterService.updateQuery(columnsToArray(columns), modelDTO.getCode());
		}
		Map<Integer, Object> parameters = createParameter(object, columns);

		Object[] result = databaseService.executeNativeQuery(query, parameters, Object[].class, connection).getFirst();

		return createMapFromArray(result, columns);
	}

	public static UUID findParentIdFromBody(LinkedHashMap<String, Object> object) {
		if (StringUtils.isNull(object.get(UpdateModel.PARENT_COLUMN_NAME))) {
			return null;
		}
		try {
			return UUID.fromString(object.get(UpdateModel.PARENT_COLUMN_NAME).toString());
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	public static Boolean processRunningWithParents(UUID modelId, UUID dataId, UUID parentId, Connection connection) {
		ModelDTO model = ModelPreviewServiceImpl.findModel(modelId);

		while (true) {
			if (dataId != null && ExecuteProcess.processRunning(null, dataId, model.getId(), connection))
				return true;

			if (!UpdateObject.tableHasParent(model))
				return false;

			UUID parent = dataId == null ? parentId : findParentId(model, dataId, connection);
			if (parent == null)
				return false;

			model = ModelPreviewServiceImpl.findModel(model.getParentId());
			dataId = parent;
		}
	}

	public static Boolean processRunningInChildren(UUID modelId, UUID dataId, CommonService commonService,
			Connection connection) {
		String query = commonService.readQueryFromFile(CHILD_PROCESS_QUERY);
		return processRunningInChildren(modelId, new UUID[] { dataId }, query, connection);
	}

	private static Boolean processRunningInChildren(UUID modelId, UUID[] parents, String query, Connection connection) {
		List<ModelDTO> children = StaticData.models.stream().filter(a -> modelId.equals(a.getParentId())).toList();

		for (ModelDTO child : children) {
			UUID[] rows = databaseService.executeNativeQuery(CHILD_ROWS_QUERY.formatted(child.getCode()),
					Map.of(1, parents), UUID.class, connection).toArray(UUID[]::new);

			if (rows.length == 0)
				continue;

			if (databaseService.executeNativeQuery(query, Map.of(1, child.getId(), 2, rows), Boolean.class, connection)
					.getFirst())
				return true;

			if (processRunningInChildren(child.getId(), rows, query, connection))
				return true;
		}
		return false;
	}

	private static UUID findParentId(ModelDTO model, UUID dataId, Connection connection) {
		String query = new String(CHECK_PARENT_PROCESS_QUERY);
		query = query.replace(MODEL_CODE_REPLACE, model.getCode());
		List<UUID> result = databaseService.executeNativeQuery(query, Map.of(1, dataId), UUID.class, connection);
		return result.isEmpty() ? null : result.getFirst();
	}

	private void checkConditions(LinkedHashMap<String, Object> object, List<ModelColumnDTO> columns,
			Connection connection) {
		for (ModelColumnDTO column : columns.stream().filter(a -> StringUtils.notNull(a.getId()))
				.sorted(Comparator.comparing(ModelColumnDTO::getRowIndex).thenComparing(ModelColumnDTO::getColumnIndex))
				.toList()) {
			if (!columnHasCondition(column.getId())) {
				continue;
			}

			List<ModelColumnConditionDTO> showableCondition = conditionForColumn(column.getId(),
					ModelColumnConditionType.SHOWABLE);
			if (!checkCondition(showableCondition, connection, object)) {
				object.put(column.getCode(), null);
				continue;
			}

			if (StringUtils.isNull(object.get(column.getCode()))) {
				List<ModelColumnConditionDTO> notNullCondition = conditionForColumn(column.getId(),
						ModelColumnConditionType.REQUIRED);
				if (notNullCondition.isEmpty()) {
					continue;
				}
				if (checkCondition(notNullCondition, connection, object))
					throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "fieldRequired",
							this.resourceBundleService.getText(column.getName()));
			}

		}

	}

	private Boolean checkCondition(List<ModelColumnConditionDTO> list, Connection connection,
			LinkedHashMap<String, Object> object) {
		for (ModelColumnConditionDTO columnCondition : list) {
			switch (columnCondition.getSearchOperation()) {
			case IS_NULL: {
				if (StringUtils.notNull(object.get(columnCondition.getConditionColumnCode())))
					return false;
				break;
			}
			case IS_NOT_NULL: {
				if (StringUtils.isNull(object.get(columnCondition.getConditionColumnCode())))
					return false;
				break;
			}
			default: {
				String query = "SELECT "
						+ SqlQueryWriterServiceImpl.conditionString("?", columnCondition.getSearchOperation());
				Map<Integer, Object> parameters = new HashMap<>();
				int index = 1;
				parameters.put(index, object.get(columnCondition.getConditionColumnCode()));
				DatabaseFilter databaseFilter = new DatabaseFilter(columnCondition.getConditionColumnCode(),
						columnCondition.getSearchOperation(), columnCondition.getConditionColumnColumnType(),
						columnCondition.getField1(), columnCondition.getField2());
				Object[] objects = SqlQueryWriterServiceImpl.createParametersForFilters(databaseFilter);
				for (Object objectValue : objects) {
					index++;
					parameters.put(index, objectValue);
				}
				Boolean checkValue = databaseService.executeNativeQuery(query, parameters, Boolean.class, connection)
						.getFirst();
				if (StringUtils.isNull(checkValue) || (!checkValue))
					return false;
				break;
			}
			}

		}

		return true;

	}

	private Boolean columnHasCondition(UUID columnId) {
		return StaticData.modelColumnsConditions.stream().filter(a -> a.getModelColumnId().equals(columnId))
				.count() > 0;
	}

	private static List<ModelColumnConditionDTO> conditionForColumn(UUID columnId, ModelColumnConditionType type) {
		return StaticData.modelColumnsConditions.stream().filter(a -> a.getModelColumnId().equals(columnId))
				.filter(a -> a.getType().equals(type)).collect(Collectors.toList());
	}

	public static Boolean columnHasConditionByType(UUID columnId, ModelColumnConditionType type) {
		return !conditionForColumn(columnId, type).isEmpty();
	}

	private Map<Integer, Object> createParameter(LinkedHashMap<String, Object> object, List<ModelColumnDTO> columns) {
		Map<Integer, Object> parameters = new HashMap<>();
		int index = 0;
		for (ModelColumnDTO column : columns) {
			if (column.getCode().equals(SqlQueryWriterServiceImpl.defaultIdColumn)) {
				continue;
			}
			index++;
			parameters.put(index, object.get(column.getCode()));

		}

		if (StringUtils.notNull(object.get(SqlQueryWriterServiceImpl.defaultIdColumn))) {
			index++;
			parameters.put(index, object.get(SqlQueryWriterServiceImpl.defaultIdColumn));
		}
		return parameters;
	}

	private void checkObject(List<ModelColumnDTO> columns, LinkedHashMap<String, Object> object,
			ResourceBundleService resourceBundleService, Connection connection) {
		for (ModelColumnDTO columnDTO : columns.stream().filter(a -> StringUtils.notNull(a.getNullable()))
				.filter(a -> !a.getNullable()).collect(Collectors.toList())) {
			if (StringUtils.notNull(object.get(columnDTO.getCode()))) {
				continue;
			}

			if (StringUtils.hasText(columnDTO.getDefaultValueSql())
					&& StringUtils.isNull(object.get(SqlQueryWriterServiceImpl.defaultIdColumn))) {
				object.put(columnDTO.getCode(), CreateForm.createDefaultValue(columnDTO.getDefaultValueSql(),
						findParentIdFromBody(object), connection));
				if (StringUtils.notNull(object.get(columnDTO.getCode())))
					continue;
			}

			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "fieldRequired",
					this.resourceBundleService.getText(columnDTO.getName()));
		}
	}

	public static List<ModelColumnDTO> findColumns(ModelDTO modelDTO) {
		List<ModelColumnDTO> list = new ArrayList<>();
		list.add(ModelColumnDTO.valueOf(SqlQueryWriterServiceImpl.defaultIdColumn, ColumnType.UUID));

		if (tableHasParent(modelDTO)) {
			list.add(ModelColumnDTO.valueOf(UpdateModel.PARENT_COLUMN_NAME, ColumnType.UUID));
		}

		list.addAll(LoadStaticData.findColumnsByModelId(modelDTO.getId()));

		return list;

	}

	private String[] columnsToArray(List<ModelColumnDTO> list) {
		return list.stream().map(a -> a.getCode()).toArray(String[]::new);
	}

	public static Boolean tableHasParent(ModelDTO modelDTO) {
		ModelDTO parentModel = ModelPreviewServiceImpl.findModel(modelDTO.getParentId());

		return parentModel.getType().equals(ModelType.TABLE);
	}

	private void transformValues(ModelDTO modelDTO, LinkedHashMap<String, Object> object, List<ModelColumnDTO> columns,
			Connection connection) {
		for (ModelColumnDTO modelColumnDTO : columns) {
			if (modelColumnDTO.getCode().equals(SqlQueryWriterServiceImpl.defaultIdColumn)) {
				continue;
			}
			String columnCode = modelColumnDTO.getCode();
			object.put(columnCode, createValue(object.get(columnCode), modelColumnDTO.getColumnType(), modelColumnDTO,
					modelDTO, connection, this.object, this.commonService));

		}

		if (StringUtils.notNull(object.get(SqlQueryWriterServiceImpl.defaultIdColumn))) {
			object.put(SqlQueryWriterServiceImpl.defaultIdColumn,
					UUID.fromString(object.get(SqlQueryWriterServiceImpl.defaultIdColumn).toString()));
		}
	}

	@SuppressWarnings("unchecked")
	public static Object createValue(Object value, ColumnType columnType, ModelColumnDTO modelColumnDTO,
			ModelDTO modelDTO, Connection connection, LinkedHashMap<String, Object> object,
			CommonService commonService) {

		if (StringUtils.isNull(value)) {
			return null;
		}

		switch (columnType) {
		case BIGDECIMAL:
			return new BigDecimal(value.toString());
		case BOOLEAN:
			return Boolean.valueOf(value.toString());
		case INTEGER:
			try {
				return new BigDecimal(value.toString()).intValueExact();
			} catch (ArithmeticException e) {
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "notWholeNumber", value);
			}
		case LOCALDATE:
			return LocalDate.parse(value.toString());
		case LOCALDATETIME:
			return LocalDateTime.parse(value.toString());
		case LOCALTIME:
			return LocalTime.parse(value.toString());
		case LONG:
			try {
				return new BigDecimal(value.toString()).longValueExact();
			} catch (ArithmeticException e) {
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "notWholeNumber", value);
			}
		case STRING:
			return value.toString();
		case UUID:
			return UUID.fromString(value.toString());
		case FILE: {
			Map<String, Object> fileObject = value instanceof FileUploadDTO file ? fileAsMap(file)
					: (Map<String, Object>) value;
			UUID rowId = StringUtils.isNull(object.get(SqlQueryWriterServiceImpl.defaultIdColumn)) ? null
					: UUID.fromString(object.get(SqlQueryWriterServiceImpl.defaultIdColumn).toString());
			return createFile(fileObject, rowId, connection, modelDTO, modelColumnDTO.getCode(), commonService);
		}
		}

		return null;
	}

	private static Map<String, Object> fileAsMap(FileUploadDTO file) {
		Map<String, Object> map = new HashMap<>();
		map.put("id", file.getId());
		map.put("fileUploadFile", file.getFileUploadFile());
		map.put("fileName", file.getFileName());
		return map;
	}

	private static UUID createFile(Map<String, Object> fileObject, UUID rowId, Connection connection, ModelDTO modelDTO,
			String columnName, CommonService commonService) {
		ModelFile modelFileFromBase = rowId == null ? null
				: DownloadModelFile.findModelFile(columnName, modelDTO, rowId, connection);
		if (StringUtils.isNull(fileObject.get("fileUploadFile"))) {

			if (StringUtils.isNull(fileObject.get("id")))
				return null;
			else {
				UUID idFromClient = UUID.fromString(fileObject.get("id").toString());
				if (modelFileFromBase == null || !idFromClient.equals(modelFileFromBase.getId()))
					throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "wrongFileID", idFromClient);
				return idFromClient;
			}

		}

		String fileName = (String) fileObject.get("fileName");

		UUID fileId = UUID.fromString(fileObject.get("fileUploadFile").toString());
		FileUpload fileUpload = databaseService.findById(fileId, FileUpload.class, connection);
		File file = createUploadFile(fileUpload, commonService);

		String mimeType = findMimeType(file);

		ModelFile modelFile = modelFileFromBase == null ? new ModelFile() : modelFileFromBase;
		modelFile.setFileName(fileName);
		modelFile.setMimeType(mimeType);
		modelFile.setPath(fileUpload.getPath());

		modelFile = databaseService.save(modelFile, connection);

		Integer version = 1;

		List<ModelFileVersionDTO> modelFileVersionDTOs = findLastestFileVersion(modelFile.getId(), connection);

		if (!modelFileVersionDTOs.isEmpty())
			version = modelFileVersionDTOs.getFirst().getVersion() + 1;

		ModelFileVersion modelFileVersion = new ModelFileVersion();
		modelFileVersion.setFileName(modelFile.getFileName());
		modelFileVersion.setMimeType(modelFile.getMimeType());
		modelFileVersion.setModelFile(modelFile);
		modelFileVersion.setPath(modelFile.getPath());
		modelFileVersion.setVersion(version);
		modelFileVersion.setCreationDate(LocalDateTime.now());
		databaseService.save(modelFileVersion, connection);

		return modelFile.getId();
	}

	public static List<ModelFileVersionDTO> findLastestFileVersion(UUID modellFileId, Connection connection) {
		DatabaseParameter databaseParameter = DatabaseParameter
				.singleFilter(DatabaseFilter.valueOf("modelFileId", modellFileId.toString()));
		databaseParameter.getOrders().add(QueryDatabaseOrder.valueOf("version", Direction.DESC));

		return databaseService.findAll(databaseParameter, ModelFileVersionDTO.class, connection);

	}

	public static String findMimeType(File file) {
		String mimeType = null;

		try {
			mimeType = tika.detect(file);
		} catch (IOException e) {
			throw new WebApplicationException(e);
		}
		return mimeType;
	}

	public static String findMimeType(byte[] bytes) {
		String mimeType = null;

		try {
			mimeType = tika.detect(bytes);
		} catch (Exception e) {
			throw new WebApplicationException(e);
		}
		return mimeType;
	}

	public static File createUploadFile(FileUpload fileUpload, CommonService commonService) {

		if (!fileUpload.getAppUser().getId().equals(commonService.getUser().getId())) {
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "wrongUser", fileUpload.getId());
		}

		File rootFile = new File(StaticData.appProperties.getProperty(FileUploadServiceImpl.PATH_FILE_PARAMETER));
		File file = new File(rootFile.getAbsolutePath() + fileUpload.getPath());

		if (!file.exists()) {
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noFile", fileUpload.getPath());
		}
		return file;
	}

	private LinkedHashMap<String, Object> createMapFromArray(Object[] objects, List<ModelColumnDTO> columns) {
		LinkedHashMap<String, Object> result = new LinkedHashMap<>();

		int index = -1;

		for (ModelColumnDTO column : columns) {
			index++;
			result.put(column.getCode(), objects[index]);
		}

		return result;
	}
}
