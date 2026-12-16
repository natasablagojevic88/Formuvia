package rs.formuvia.common.service.impl;

import java.util.UUID;

import org.jvnet.hk2.annotations.Service;
import org.modelmapper.ModelMapper;

import jakarta.inject.Inject;
import rs.formuvia.common.dto.TranslationDTO;
import rs.formuvia.common.entity.Translation;
import rs.formuvia.common.service.TranslationService;
import rs.formuvia.database.enums.SearchOperation;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;
import rs.formuvia.exceptions.UniqueException;
import rs.formuvia.utils.StringUtils;

@Service
public class TranslationServiceImpl implements TranslationService {

	@Inject
	private DatabaseService databaseService;

	private ModelMapper modelMapper = new ModelMapper();

	@Override
	public DatabaseTable<TranslationDTO> getTable(DatabaseParameter databaseParameter) {
		// TODO Auto-generated method stub
		return databaseService.createTable(databaseParameter, TranslationDTO.class);
	}

	@Override
	public TranslationDTO getTranslation(UUID id) {
		Translation translation = this.databaseService.findById(id, Translation.class);
		return this.modelMapper.map(translation, TranslationDTO.class);
	}

	@Override
	public TranslationDTO getUpdate(TranslationDTO translationDTO) {
		Translation translation = StringUtils.isNull(translationDTO.getId()) ? new Translation()
				: this.databaseService.findById(translationDTO.getId(), Translation.class);

		DatabaseParameter uniqueParameters = DatabaseParameter
				.singleFilter(DatabaseFilter.valueOf("code", translationDTO.getCode()));
		if (StringUtils.notNull(translationDTO.getId()))
			uniqueParameters.getFilters()
					.add(DatabaseFilter.valueOf("id", SearchOperation.NOT_EQUALS, translationDTO.getId().toString()));

		if (this.databaseService.exists(uniqueParameters, TranslationDTO.class))
			throw new UniqueException(UniqueException.findFieldFromList(TranslationDTO.class, "code"),
					translationDTO.getCode());

		this.modelMapper.map(translationDTO, translation);

		translation = this.databaseService.save(translation);

		return getTranslation(translation.getId());
	}

	@Override
	public void getDelete(UUID id) {
		Translation translation = this.databaseService.findById(id, Translation.class);
		this.databaseService.delete(translation);

	}

}
