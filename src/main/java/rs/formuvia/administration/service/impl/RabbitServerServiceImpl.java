package rs.formuvia.administration.service.impl;

import java.net.HttpURLConnection;
import java.util.UUID;

import org.jvnet.hk2.annotations.Service;
import org.modelmapper.ModelMapper;

import jakarta.inject.Inject;
import rs.formuvia.administration.dto.RabbitServerDTO;
import rs.formuvia.administration.entity.RabbitServer;
import rs.formuvia.administration.service.RabbitServerService;
import rs.formuvia.administration.utils.RabbitServerDelete;
import rs.formuvia.administration.utils.RabbitServerUpdate;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.utils.RabbitConnection;

@Service
public class RabbitServerServiceImpl implements RabbitServerService {

	@Inject
	private DatabaseService databaseService;

	private ModelMapper modelMapper = new ModelMapper();

	@Override
	public DatabaseTable<RabbitServerDTO> getTable(DatabaseParameter databaseParameter) {
		DatabaseTable<RabbitServerDTO> databaseTable = databaseService.createTable(databaseParameter,
				RabbitServerDTO.class);
		databaseTable.getList().forEach(e -> {
			e.setPassword(null);
		});
		return databaseTable;
	}

	@Override
	public RabbitServerDTO getUpdate(RabbitServerDTO rabbitServerDTO) {
		RabbitServerUpdate rabbitServerUpdate = new RabbitServerUpdate(rabbitServerDTO);
		return this.databaseService.executeQuery(rabbitServerUpdate);
	}

	@Override
	public RabbitServerDTO getRabbitServer(UUID id) {
		RabbitServer rabbitServer = this.databaseService.findById(id, RabbitServer.class);
		RabbitServerDTO rabbitServerDTO = modelMapper.map(rabbitServer, RabbitServerDTO.class);
		rabbitServerDTO.setPassword(null);
		return rabbitServerDTO;
	}

	@Override
	public void getDelete(UUID id) {
		RabbitServerDelete rabbitServerDelete = new RabbitServerDelete(id);
		this.databaseService.executeQuery(rabbitServerDelete);
	}

	@Override
	public void getCheckConnection(UUID id) {
		if (!RabbitConnection.checkConnection(id))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "rabbitConnectionNotWorking", id);
	}

}
