package rs.formuvia.bpm.service.impl;

import java.util.UUID;

import org.jvnet.hk2.annotations.Service;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.Context;
import rs.formuvia.bpm.service.BpmProcessExecuteService;
import rs.formuvia.bpm.utils.ExecuteProcess;
import rs.formuvia.database.service.DatabaseService;

@Service
public class BpmProcessExecuteServiceImpl implements BpmProcessExecuteService {

	@Inject
	private DatabaseService databaseService;

	@Context
	private HttpServletRequest httpServletRequest;

	@Override
	public void executeProcess(UUID processModelId, UUID dataId) {
		ExecuteProcess executeProcess = new ExecuteProcess(httpServletRequest, processModelId, dataId);
		this.databaseService.executeQuery(executeProcess);
	}

}
