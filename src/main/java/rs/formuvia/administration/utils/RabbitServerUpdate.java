package rs.formuvia.administration.utils;

import java.sql.Connection;

import org.modelmapper.ModelMapper;
import org.modelmapper.PropertyMap;

import rs.formuvia.administration.dto.RabbitServerDTO;
import rs.formuvia.administration.entity.RabbitServer;
import rs.formuvia.database.enums.SearchOperation;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.exceptions.NotNullException;
import rs.formuvia.exceptions.UniqueException;
import rs.formuvia.utils.StringUtils;

public class RabbitServerUpdate implements ExecuteQuery<RabbitServerDTO> {

	private final RabbitServerDTO rabbitServerDTO;

	private DatabaseService databaseService = new DatabaseServiceImpl();
	private ModelMapper modelMapper = new ModelMapper();

	public RabbitServerUpdate(RabbitServerDTO rabbitServerDTO) {
		this.rabbitServerDTO = rabbitServerDTO;
	}

	@Override
	public RabbitServerDTO execute(Connection connection) throws Exception {
		RabbitServer rabbitServer = StringUtils.isNull(rabbitServerDTO.getId()) ? new RabbitServer()
				: this.databaseService.findById(rabbitServerDTO.getId(), RabbitServer.class, connection);

		if (StringUtils.isNull(rabbitServerDTO.getId())) {
			if (StringUtils.isNull(rabbitServerDTO.getPassword()))
				throw new NotNullException(UniqueException.findFieldFromList(RabbitServerDTO.class, "password"));
			rabbitServer.setPassword(rabbitServerDTO.getPassword());
		} else {
			if (StringUtils.notNull(rabbitServerDTO.getPassword()))
				rabbitServer.setPassword(rabbitServerDTO.getPassword());
		}

		DatabaseParameter uniqueParameter = DatabaseParameter
				.singleFilter(DatabaseFilter.valueOf("name", rabbitServerDTO.getName()));
		if (StringUtils.notNull(rabbitServerDTO.getId()))
			uniqueParameter.getFilters()
					.add(DatabaseFilter.valueOf("id", SearchOperation.NOT_EQUALS, rabbitServerDTO.getId().toString()));

		if (databaseService.exists(uniqueParameter, RabbitServerDTO.class, connection))
			throw new UniqueException(UniqueException.findFieldFromList(RabbitServerDTO.class, "name"),
					rabbitServerDTO.getName());

		customModelMapper().map(rabbitServerDTO, rabbitServer);

		rabbitServer = this.databaseService.save(rabbitServer, connection);
		RabbitServerDTO rabbitServerOut = modelMapper.map(rabbitServer, RabbitServerDTO.class);
		rabbitServerOut.setPassword(null);

		return rabbitServerOut;
	}

	private ModelMapper customModelMapper() {
		ModelMapper modelMapper = new ModelMapper();
		modelMapper.addMappings(new PropertyMap<RabbitServerDTO, RabbitServer>() {

			@Override
			protected void configure() {
				skip(destination.getPassword());

			}
		});
		return modelMapper;
	}

}
