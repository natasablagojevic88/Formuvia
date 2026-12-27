package rs.formuvia.common.service;

import rs.formuvia.common.dto.SystemConfigurationDTO;

public interface SystemConfigurationService {

	SystemConfigurationDTO getSystemConfiguration();

	SystemConfigurationDTO getSystemConfigurationUpdate(SystemConfigurationDTO systemConfigurationDTO);

}
