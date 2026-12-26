package rs.formuvia.export.service;

import java.util.List;
import java.util.UUID;

import jakarta.ws.rs.core.Response;
import rs.formuvia.export.dto.ChooseRoutineDTO;

public interface ExportSchemaService {

	Response getExportSchema(List<ChooseRoutineDTO> additionalRoutines);

	List<ChooseRoutineDTO> getExportRoutines();

	void getImportSchema(UUID fileUploadDTO);
}
