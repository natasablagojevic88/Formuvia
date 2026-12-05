package rs.formuvia.common.service.impl;

import org.jvnet.hk2.annotations.Service;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.Context;
import rs.formuvia.common.dto.HomeDTO;
import rs.formuvia.common.service.HomeService;
import rs.formuvia.common.utils.CreateHome;
import rs.formuvia.database.service.DatabaseService;

@Service
public class HomeServiceImpl implements HomeService {

	@Context
	private HttpServletRequest httpServletRequest;

	@Inject
	private DatabaseService databaseService;

	@Override
	public HomeDTO getHome() {
		CreateHome createHome = new CreateHome(httpServletRequest);
		return databaseService.executeQuery(createHome);
	}

}
