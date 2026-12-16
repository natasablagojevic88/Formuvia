package rs.formuvia.common.service;

import java.util.UUID;

import rs.formuvia.common.dto.TranslationDTO;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;

public interface TranslationService {

	DatabaseTable<TranslationDTO> getTable(DatabaseParameter databaseParameter);

	TranslationDTO getTranslation(UUID id);

	TranslationDTO getUpdate(TranslationDTO translationDTO);

	void getDelete(UUID id);
}
