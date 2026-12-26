package rs.formuvia.model.utils;

import java.sql.Connection;

import org.modelmapper.ModelMapper;

import rs.formuvia.database.enums.SearchOperation;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.exceptions.UniqueException;
import rs.formuvia.model.dto.ModelProcedureDTO;
import rs.formuvia.model.entity.ModelProcedure;
import rs.formuvia.model.service.impl.ModelServiceImpl;
import rs.formuvia.utils.StringUtils;

public class UpdateModelProcedure implements ExecuteQuery<ModelProcedureDTO> {

	private final ModelProcedureDTO modelProcedureDTO;

	private DatabaseService databaseService = new DatabaseServiceImpl();
	private ModelMapper modelMapper = new ModelMapper();

	public UpdateModelProcedure(ModelProcedureDTO modelProcedureDTO) {
		this.modelProcedureDTO = modelProcedureDTO;
	}

	@Override
	public ModelProcedureDTO execute(Connection connection) throws Exception {
		ModelProcedure modelProcedure = StringUtils.isNull(modelProcedureDTO.getId()) ? new ModelProcedure()
				: this.databaseService.findById(modelProcedureDTO.getId(), ModelProcedure.class, connection);

		DatabaseParameter databaseParameter = new DatabaseParameter();
		databaseParameter.getFilters().add(DatabaseFilter.valueOf("name", modelProcedureDTO.getName()));
		databaseParameter.getFilters()
				.add(DatabaseFilter.valueOf("modelId", modelProcedureDTO.getModelId().toString()));

		if (StringUtils.notNull(modelProcedureDTO.getId()))
			databaseParameter.getFilters().add(
					DatabaseFilter.valueOf("id", SearchOperation.NOT_EQUALS, modelProcedureDTO.getId().toString()));

		if (this.databaseService.exists(databaseParameter, ModelProcedureDTO.class, connection))
			throw new UniqueException(UniqueException.findFieldFromList(ModelProcedureDTO.class, "name"),
					modelProcedureDTO.getName());

		ModelServiceImpl.checkProcedureExists(modelProcedureDTO.getProcedure(), connection);

		this.modelMapper.map(modelProcedureDTO, modelProcedure);
		modelProcedure = this.databaseService.save(modelProcedure, connection);

		return this.modelMapper.map(modelProcedure, ModelProcedureDTO.class);
	}

}
