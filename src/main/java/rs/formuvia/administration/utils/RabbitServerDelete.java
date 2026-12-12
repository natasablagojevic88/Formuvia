package rs.formuvia.administration.utils;

import java.sql.Connection;
import java.util.UUID;

import rs.formuvia.administration.entity.RabbitServer;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.ExecuteQuery;

public class RabbitServerDelete implements ExecuteQuery<Void> {

	private final UUID id;

	private DatabaseService databaseService = new DatabaseServiceImpl();

	public RabbitServerDelete(UUID id) {
		this.id = id;
	}

	@Override
	public Void execute(Connection connection) throws Exception {
		RabbitServer rabbitServer = this.databaseService.findById(id, RabbitServer.class, connection);
		this.databaseService.delete(rabbitServer, connection);
		return null;
	}

}
