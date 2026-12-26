package rs.formuvia.report.service.impl;

import java.util.List;
import java.util.UUID;

import org.jvnet.hk2.annotations.Service;
import org.modelmapper.ModelMapper;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.Context;
import rs.formuvia.database.enums.Direction;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;
import rs.formuvia.database.utils.QueryDatabaseOrder;
import rs.formuvia.quartz.dto.JobItemDTO;
import rs.formuvia.quartz.utils.JobDelete;
import rs.formuvia.quartz.utils.JobItemUpdate;
import rs.formuvia.report.dto.ReportDTO;
import rs.formuvia.report.dto.ReportParameterDTO;
import rs.formuvia.report.entity.Report;
import rs.formuvia.report.entity.ReportParameter;
import rs.formuvia.report.service.ReportService;
import rs.formuvia.report.utils.UpdateReport;
import rs.formuvia.report.utils.UpdateReportParameter;

@Service
public class ReportServiceImpl implements ReportService {

	@Inject
	private DatabaseService databaseService;

	private ModelMapper modelMapper = new ModelMapper();

	@Context
	private HttpServletRequest httpServletRequest;

	@Override
	public DatabaseTable<ReportDTO> getTable(DatabaseParameter databaseParameter, UUID reportGroupId) {
		databaseParameter.getFilters().add(DatabaseFilter.valueOf("reportGroupId", reportGroupId.toString()));
		return databaseService.createTable(databaseParameter, ReportDTO.class);
	}

	@Override
	public ReportDTO getReport(UUID id) {
		Report report = this.databaseService.findById(id, Report.class);
		return modelMapper.map(report, ReportDTO.class);
	}

	@Override
	public ReportDTO updateReport(ReportDTO reportDTO) {

		UpdateReport updateReport = new UpdateReport(this.httpServletRequest, reportDTO);
		return this.databaseService.executeQuery(updateReport);
	}

	@Override
	public void deleteReport(UUID id) {
		Report report = this.databaseService.findById(id, Report.class);
		this.databaseService.delete(report);

	}

	@Override
	public DatabaseTable<ReportParameterDTO> getParameterTable(DatabaseParameter databaseParameter, UUID reportId) {
		databaseParameter.getFilters().add(DatabaseFilter.valueOf("reportId", reportId.toString()));
		return this.databaseService.createTable(databaseParameter, ReportParameterDTO.class);
	}

	@Override
	public ReportParameterDTO getParameterUpdate(ReportParameterDTO reportParameterDTO) {
		UpdateReportParameter updateReportParameter = new UpdateReportParameter(reportParameterDTO);
		return this.databaseService.executeQuery(updateReportParameter);
	}

	@Override
	public void getParameterDelete(UUID id) {
		ReportParameter reportParameter = this.databaseService.findById(id, ReportParameter.class);
		this.databaseService.delete(reportParameter);

	}

	@Override
	public Integer getParameterOrderNumber(UUID reportId) {
		DatabaseParameter databaseParameter = DatabaseParameter
				.singleFilter(new DatabaseFilter[] { DatabaseFilter.valueOf("reportId", reportId.toString()) });
		databaseParameter.getOrders().add(QueryDatabaseOrder.valueOf("orderNumber", Direction.DESC));

		List<ReportParameterDTO> list = this.databaseService.findAll(databaseParameter, ReportParameterDTO.class);

		return list.isEmpty() ? 1 : list.getFirst().getOrderNumber() + 1;
	}

	@Override
	public DatabaseTable<JobItemDTO> getJobTable(DatabaseParameter databaseParameter, UUID reportId, UUID modelId) {

		if (reportId != null)
			databaseParameter.getFilters().add(DatabaseFilter.valueOf("reportId", reportId.toString()));

		if (modelId != null)
			databaseParameter.getFilters().add(DatabaseFilter.valueOf("modelId", modelId.toString()));

		return this.databaseService.createTable(databaseParameter, JobItemDTO.class);
	}

	@Override
	public JobItemDTO getJobUpdate(JobItemDTO jobItemDTO, Boolean fromReport, Boolean fromModel) {
		JobItemUpdate jobItemUpdate = new JobItemUpdate(jobItemDTO, fromReport, fromModel);
		return this.databaseService.executeQuery(jobItemUpdate);
	}

	@Override
	public void getJobDelete(UUID id) {
		JobDelete jobDelete = new JobDelete(id);
		this.databaseService.executeQuery(jobDelete);
	}

}
