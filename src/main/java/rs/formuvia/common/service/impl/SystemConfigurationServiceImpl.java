package rs.formuvia.common.service.impl;

import java.net.HttpURLConnection;
import java.util.List;

import org.jvnet.hk2.annotations.Service;
import org.modelmapper.ModelMapper;

import jakarta.inject.Inject;
import rs.formuvia.common.dto.SystemConfigurationDTO;
import rs.formuvia.common.entity.SystemConfiguration;
import rs.formuvia.common.service.SystemConfigurationService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.NotNullException;
import rs.formuvia.exceptions.UniqueException;
import rs.formuvia.utils.StringUtils;

@Service
public class SystemConfigurationServiceImpl implements SystemConfigurationService {

	@Inject
	private DatabaseService databaseService;

	private ModelMapper modelMapper = new ModelMapper();

	public static final String CODE_TO_REPLACE = "#CODE#";

	@Override
	public SystemConfigurationDTO getSystemConfiguration() {
		List<SystemConfigurationDTO> systemConfigurations = this.databaseService.findAll(null,
				SystemConfigurationDTO.class);
		if (systemConfigurations.isEmpty())
			return new SystemConfigurationDTO();

		return systemConfigurations.getFirst();
	}

	@Override
	public SystemConfigurationDTO getSystemConfigurationUpdate(SystemConfigurationDTO systemConfigurationDTO) {

		if (systemConfigurationDTO.getUseMfa()) {
			if (StringUtils.isNull(systemConfigurationDTO.getSmtpId()))
				throw new NotNullException(UniqueException.findFieldFromList(SystemConfigurationDTO.class, "smtpId"));

			if (StringUtils.isNull(systemConfigurationDTO.getMfaMailSubject()))
				throw new NotNullException(
						UniqueException.findFieldFromList(SystemConfigurationDTO.class, "mfaMailSubject"));

			if (StringUtils.isNull(systemConfigurationDTO.getMfaMailBody()))
				throw new NotNullException(
						UniqueException.findFieldFromList(SystemConfigurationDTO.class, "mfaMailBody"));

			if (StringUtils.isNull(systemConfigurationDTO.getMaxCount()))
				throw new NotNullException(UniqueException.findFieldFromList(SystemConfigurationDTO.class, "maxCount"));

			if (!systemConfigurationDTO.getMfaMailBody().contains(CODE_TO_REPLACE))
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "mfaMailBodyMustContainsCode",
						CODE_TO_REPLACE);
		} else {
			systemConfigurationDTO.setSmtpId(null);
			systemConfigurationDTO.setMfaMailBody(null);
			systemConfigurationDTO.setMfaMailSubject(null);
			systemConfigurationDTO.setMaxCount(null);
		}

		List<SystemConfiguration> systemConfigurations = this.databaseService.findAll(null, SystemConfiguration.class);
		SystemConfiguration systemConfiguration = new SystemConfiguration();
		if (!systemConfigurations.isEmpty())
			systemConfiguration = systemConfigurations.getFirst();

		systemConfigurationDTO.setId(systemConfiguration.getId());

		modelMapper.map(systemConfigurationDTO, systemConfiguration);

		systemConfiguration = this.databaseService.save(systemConfiguration);

		return this.modelMapper.map(systemConfiguration, SystemConfigurationDTO.class);
	}

}
