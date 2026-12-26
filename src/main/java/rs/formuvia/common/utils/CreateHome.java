package rs.formuvia.common.utils;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

import org.modelmapper.ModelMapper;

import jakarta.servlet.http.HttpServletRequest;
import rs.formuvia.bpm.service.BpmProcessExecuteService;
import rs.formuvia.bpm.service.impl.BpmProcessExecuteServiceImpl;
import rs.formuvia.common.dto.HomeDTO;
import rs.formuvia.common.dto.LastJobsDTO;
import rs.formuvia.common.dto.LastTaskDTO;
import rs.formuvia.common.dto.LastTrackRowsDTO;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.common.service.JobService;
import rs.formuvia.common.service.ResourceBundleService;
import rs.formuvia.common.service.impl.CommonServiceImpl;
import rs.formuvia.common.service.impl.JobServiceImpl;
import rs.formuvia.common.service.impl.ResourceBundleServiceImpl;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.ExecuteQuery;

public class CreateHome implements ExecuteQuery<HomeDTO> {

	private final HttpServletRequest httpServletRequest;

	private JobService jobService = new JobServiceImpl();
	private BpmProcessExecuteService bpmProcessExecuteService = new BpmProcessExecuteServiceImpl();
	private ModelMapper modelMapper = new ModelMapper();
	private DatabaseService databaseService = new DatabaseServiceImpl();

	private CommonService commonService;
	private ResourceBundleService resourceBundleService;

	private final Integer LIMIT = 5;
	private final String TRACK_QUERY = "lastTrackRows.sql";

	public CreateHome(HttpServletRequest httpServletRequest) {
		this.httpServletRequest = httpServletRequest;
		this.commonService = new CommonServiceImpl(this.httpServletRequest);
		this.resourceBundleService = new ResourceBundleServiceImpl(httpServletRequest);
	}

	@Override
	public HomeDTO execute(Connection connection) throws Exception {
		HomeDTO homeDTO = new HomeDTO();

		List<LastJobsDTO> jobs = jobService
				.getList(null, 6, LIMIT, this.commonService, resourceBundleService, connection).stream()
				.map(a -> modelMapper.map(a, LastJobsDTO.class)).toList();
		homeDTO.setJobs(jobs);

		List<LastTaskDTO> tasks = bpmProcessExecuteService
				.getListTasks(this.resourceBundleService, commonService, LIMIT, connection).stream()
				.map(a -> this.modelMapper.map(a, LastTaskDTO.class)).toList();
		homeDTO.setTasks(tasks);

		Map<Integer, Object> trackParameters = Map.of(1, commonService.getUser().getId(), 2, this.LIMIT);
		List<LastTrackRowsDTO> tracks = this.databaseService.executeNativeQuery(
				this.commonService.readQueryFromFile(TRACK_QUERY), trackParameters, LastTrackRowsDTO.class, connection);
		homeDTO.setTracks(tracks);
		homeDTO.getTracks().forEach(a -> {
			a.setName(this.resourceBundleService.getText(a.getName()));
		});

		return homeDTO;
	}

}
