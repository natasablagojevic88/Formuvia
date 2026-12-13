package rs.formuvia.model.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import rs.formuvia.common.dto.ComboboxDTO;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;
import rs.formuvia.model.dto.ModelDTO;
import rs.formuvia.model.dto.ModelJasperDTO;
import rs.formuvia.model.dto.ModelProcedureDTO;
import rs.formuvia.model.dto.ModelRabbitDTO;
import rs.formuvia.model.dto.ModelTreeDTO;
import rs.formuvia.model.dto.ModelTriggerDTO;

public interface ModelService {

	ModelDTO getUpdate(ModelDTO modelDTO);

	ModelDTO getModel(UUID id);

	void getDelete(UUID id);

	ModelTreeDTO getTree();

	LinkedHashMap<UUID, List<ComboboxDTO>> getModelListOfValuesColumns(UUID id);

	ModelProcedureDTO getUpdateModelProcedure(ModelProcedureDTO modelProcedureDTO);

	void getDeleteModelProcedure(UUID id);

	ModelTriggerDTO getUpdateModelTrigger(@Valid ModelTriggerDTO modelTriggerDTO);

	void getDeleteModelTrigger(UUID id);

	ModelJasperDTO getUpdateModelJasper(ModelJasperDTO modelTriggerDTO);

	void getDeleteModelJasper(UUID id);

	DatabaseTable<ModelRabbitDTO> getRabbitList(DatabaseParameter databaseParameter, UUID modelId);

	ModelRabbitDTO getUpdateRabbit(ModelRabbitDTO modelRabbitDTO);

	ModelRabbitDTO getRabbit(UUID id);

	void getRabbitDelete(UUID id);

}
