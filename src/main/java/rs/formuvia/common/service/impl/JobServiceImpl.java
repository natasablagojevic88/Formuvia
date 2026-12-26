package rs.formuvia.common.service.impl;

import java.net.HttpURLConnection;
import java.sql.Connection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jvnet.hk2.annotations.Service;
import org.quartz.JobDetail;
import org.quartz.SchedulerException;

import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import rs.formuvia.common.dto.JobListDTO;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.common.service.JobService;
import rs.formuvia.common.service.ResourceBundleService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.quartz.dto.JobItemDTO;
import rs.formuvia.quartz.dto.JobLogDTO;
import rs.formuvia.quartz.utils.JobItemUpdate;
import rs.formuvia.utils.StaticData;

@Service
public class JobServiceImpl implements JobService {

	@Inject
	private CommonService commonService;

	@Inject
	private DatabaseService databaseService;

	@Inject
	private ResourceBundleService resourceBundleService;

	private final String JOB_LIST_QUERY = "listJobs.sql";

	@Override
	public List<JobListDTO> getList(UUID id) {
		Map<Integer, Object> parameters = createParameters(id, null, null, this.commonService);
		List<JobListDTO> list = databaseService.executeNativeQuery(commonService.readQueryFromFile(JOB_LIST_QUERY),
				parameters, JobListDTO.class);
		list.forEach(a -> a.setName(this.resourceBundleService.getText(a.getName())));
		return list;
	}

	private Map<Integer, Object> createParameters(UUID id, Integer columnSort, Integer limit,
			CommonService commonService) {
		return Map.of(1, JobItemUpdate.REPORT_QUARTZ_GROUP, 2, commonService.getRoles().stream().toArray(String[]::new),
				3, id == null ? "%" : id.toString(), 4, columnSort == null ? 1 : columnSort, 5,
				columnSort == null ? 1 : columnSort, 6, limit == null ? Integer.MAX_VALUE : limit);
	}

	@Override
	public List<JobListDTO> getList(UUID id, Integer columnSort, Integer limit, CommonService commonService,
			ResourceBundleService resourceBundleService, Connection connection) {
		Map<Integer, Object> parameters = createParameters(id, columnSort, limit, commonService);
		DatabaseService databaseService = new DatabaseServiceImpl();
		List<JobListDTO> list = databaseService.executeNativeQuery(commonService.readQueryFromFile(JOB_LIST_QUERY),
				parameters, JobListDTO.class, connection);
		list.forEach(a -> a.setName(resourceBundleService.getText(a.getName())));
		return list;
	}

	@Override
	public JobListDTO getJob(UUID id) {
		List<JobListDTO> list = getList(id);

		if (list.isEmpty())
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noJobFound", id);
		return list.getFirst();
	}

	@Override
	public void getExecute(UUID id) {
		getJob(id);
		JobItemDTO jobItemDTO = this.databaseService.findById(id, JobItemDTO.class);
		JobDetail jobDetail = JobItemUpdate.createJobDetail(jobItemDTO.getName(), jobItemDTO.getReportId(), id,
				jobItemDTO.getModelId());

		if (StaticData.databaseScheduler == null)
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noSchedulerFound", null);

		try {
			if (!StaticData.databaseScheduler.checkExists(jobDetail.getKey()))
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noJobFound", id);
		} catch (SchedulerException e) {
			throw new WebApplicationException(e);
		}

		try {
			StaticData.databaseScheduler.triggerJob(jobDetail.getKey());
		} catch (SchedulerException e) {
			throw new WebApplicationException(e);
		}

	}

	@Override
	public DatabaseTable<JobLogDTO> getJobLogs(UUID id, DatabaseParameter databaseParameter) {
		getJob(id);
		databaseParameter.getFilters().add(DatabaseFilter.valueOf("jobItemId", id.toString()));
		return this.databaseService.createTable(databaseParameter, JobLogDTO.class);
	}

}
