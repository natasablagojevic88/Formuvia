package rs.formuvia.common.service;

import rs.formuvia.common.dto.LoginCodeDTO;
import rs.formuvia.common.dto.LoginDTO;

public interface LoginService {

	void login(LoginDTO loginDTO);

	void logout();

	void getLoginCode(LoginCodeDTO loginCodeDTO);
}
