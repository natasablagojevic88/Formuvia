package rs.formuvia.report.utils;

import java.sql.Connection;

import org.modelmapper.ModelMapper;

import rs.formuvia.database.enums.SearchOperation;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.exceptions.UniqueException;
import rs.formuvia.report.dto.ReportGroupDTO;
import rs.formuvia.report.entity.ReportGroup;
import rs.formuvia.utils.StringUtils;

public class UpdateReportGroup implements ExecuteQuery<ReportGroupDTO> {

	private final ReportGroupDTO reportGroupDTO;

	private DatabaseService databaseService = new DatabaseServiceImpl();
	private ModelMapper modelMapper = new ModelMapper();

	public UpdateReportGroup(ReportGroupDTO reportGroupDTO) {
		this.reportGroupDTO = reportGroupDTO;
	}

	@Override
	public ReportGroupDTO execute(Connection connection) throws Exception {
		ReportGroup reportGroup = StringUtils.isNull(reportGroupDTO.getId()) ? new ReportGroup()
				: this.databaseService.findById(reportGroupDTO.getId(), ReportGroup.class, connection);

		DatabaseParameter databaseParameterUnique = DatabaseParameter
				.singleFilter(new DatabaseFilter[] { DatabaseFilter.valueOf("name", reportGroupDTO.getName()) });

		if (StringUtils.notNull(reportGroupDTO.getId()))
			databaseParameterUnique.getFilters()
					.add(DatabaseFilter.valueOf("id", SearchOperation.NOT_EQUALS, reportGroupDTO.getId().toString()));

		if (this.databaseService.exists(databaseParameterUnique, ReportGroupDTO.class, connection))
			throw new UniqueException(UniqueException.findFieldFromList(ReportGroupDTO.class, "name"),
					reportGroupDTO.getName());

		this.modelMapper.map(reportGroupDTO, reportGroup);

		reportGroup = this.databaseService.save(reportGroup, connection);
		return modelMapper.map(reportGroup, ReportGroupDTO.class);
	}

}
