package rs.formuvia.administration.service;

import java.util.UUID;

import rs.formuvia.administration.dto.RabbitServerDTO;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;

public interface RabbitServerService {

	DatabaseTable<RabbitServerDTO> getTable(DatabaseParameter databaseParameter);

	RabbitServerDTO getUpdate(RabbitServerDTO rabbitServerDTO);

	RabbitServerDTO getRabbitServer(UUID id);

	void getDelete(UUID id);

	void getCheckConnection(UUID id);

}
