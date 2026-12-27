package rs.formuvia.export.service.impl;

import java.net.HttpURLConnection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jvnet.hk2.annotations.Service;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.utils.LoadStaticData;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.export.dto.ChooseRoutineDTO;
import rs.formuvia.export.service.ExportSchemaService;
import rs.formuvia.export.utils.CreateExportSchema;
import rs.formuvia.export.utils.FuncProcDefinition;
import rs.formuvia.export.utils.ImportSchema;
import rs.formuvia.utils.StaticData;
import rs.formuvia.utils.StringUtils;

@Service
public class ExportSchemaServiceImpl implements ExportSchemaService {

	@Inject
	private DatabaseService databaseService;

	@Inject
	private CommonService commonService;

	@Context
	private HttpServletRequest httpServletRequest;

	@Override
	public Response getExportSchema(List<ChooseRoutineDTO> additionalRoutines) {
		CreateExportSchema createExportSchema = new CreateExportSchema(additionalRoutines);
		return databaseService.executeQuery(createExportSchema);

	}

	@Override
	public List<ChooseRoutineDTO> getExportRoutines() {
		List<FuncProcDefinition> funcProcDefinitions = this.databaseService.executeNativeQuery(
				commonService.readQueryFromFile(CreateExportSchema.PROC_QUERY), null, FuncProcDefinition.class);

		List<ChooseRoutineDTO> list = funcProcDefinitions.stream()
				.map(a -> new ChooseRoutineDTO(a.getName(), a.getType(), false)).distinct()
				.sorted(Comparator.comparing(ChooseRoutineDTO::getName)).toList();

		StaticData.modelColumns.stream().filter(a -> StringUtils.hasText(a.getChangeValueFunction()))
				.collect(Collectors.toList()).forEach(a -> {
					list.stream().filter(b -> b.getType().equals(CreateExportSchema.FUNCTION_TYPE))
							.filter(b -> b.getName().equals(a.getChangeValueFunction())).findFirst()
							.orElseThrow(() -> new CommonException(HttpURLConnection.HTTP_BAD_REQUEST,
									"noFunctionFound", a.getChangeValueFunction()))
							.setUsed(true);
				});

		StaticData.modelProcedures.stream().filter(a -> StringUtils.notNull(a.getProcedure()))
				.collect(Collectors.toList()).forEach(a -> {
					list.stream().filter(b -> b.getType().equals(CreateExportSchema.PROCEDURE_TYPE))
							.filter(b -> b.getName().equals(a.getProcedure())).findFirst()
							.orElseThrow(() -> new CommonException(HttpURLConnection.HTTP_BAD_REQUEST,
									"noProcedureFound", a.getProcedure()))
							.setUsed(true);
				});

		StaticData.modelTriggers.stream().filter(a -> StringUtils.hasText(a.getFunctionName()))
				.collect(Collectors.toList()).forEach(a -> {
					list.stream().filter(b -> b.getType().equals(CreateExportSchema.FUNCTION_TYPE))
							.filter(b -> b.getName().equals(a.getFunctionName())).findFirst()
							.orElseThrow(() -> new CommonException(HttpURLConnection.HTTP_BAD_REQUEST,
									"noFunctionFound", a.getFunctionName()))
							.setUsed(true);
				});

		return list;
	}

	@Override
	public void getImportSchema(UUID fileUploadDTO) {
		ImportSchema importSchema = new ImportSchema(httpServletRequest, fileUploadDTO);
		this.databaseService.executeQuery(importSchema);
		this.databaseService.executeQuery(new LoadStaticData());

	}

}
