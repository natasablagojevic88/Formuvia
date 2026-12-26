package rs.formuvia.report.service.impl;

import java.util.UUID;

import org.jvnet.hk2.annotations.Service;
import org.modelmapper.ModelMapper;

import jakarta.inject.Inject;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;
import rs.formuvia.report.dto.ReportGroupDTO;
import rs.formuvia.report.entity.ReportGroup;
import rs.formuvia.report.service.ReportGroupService;
import rs.formuvia.report.utils.UpdateReportGroup;

@Service
public class ReportGroupServiceImpl implements ReportGroupService {

	@Inject
	private DatabaseService databaseService;

	private ModelMapper modelMapper = new ModelMapper();

	@Override
	public DatabaseTable<ReportGroupDTO> createTable(DatabaseParameter databaseParameter) {

		return databaseService.createTable(databaseParameter, ReportGroupDTO.class);
	}

	@Override
	public ReportGroupDTO getReportGroup(UUID id) {
		ReportGroup reportGroup = this.databaseService.findById(id, ReportGroup.class);
		return modelMapper.map(reportGroup, ReportGroupDTO.class);
	}

	@Override
	public ReportGroupDTO getUpdate(ReportGroupDTO reportGroupDTO) {
		UpdateReportGroup updateReportGroup = new UpdateReportGroup(reportGroupDTO);

		return this.databaseService.executeQuery(updateReportGroup);
	}

	@Override
	public void getDelete(UUID id) {
		ReportGroup reportGroup = this.databaseService.findById(id, ReportGroup.class);
		this.databaseService.delete(reportGroup);

	}

}
