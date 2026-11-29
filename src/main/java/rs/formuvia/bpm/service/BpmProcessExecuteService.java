package rs.formuvia.bpm.service;

import java.util.UUID;

public interface BpmProcessExecuteService {

	void executeProcess(UUID processModelId, UUID dataId);

}
