package rs.formuvia.common.service.impl;

import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.jvnet.hk2.annotations.Service;

import at.favre.lib.crypto.bcrypt.BCrypt;
import jakarta.inject.Inject;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import rs.formuvia.administration.entity.AppUser;
import rs.formuvia.administration.entity.Smtp;
import rs.formuvia.common.dto.LoginCodeDTO;
import rs.formuvia.common.dto.LoginDTO;
import rs.formuvia.common.dto.SystemConfigurationDTO;
import rs.formuvia.common.entity.Token;
import rs.formuvia.common.entity.TokenCount;
import rs.formuvia.common.enums.TokenType;
import rs.formuvia.common.service.LoginService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.UnAuthorizedException;
import rs.formuvia.exceptions.WrongLoginException;
import rs.formuvia.utils.CustomContainerRequestFilter;
import rs.formuvia.utils.StaticData;
import rs.formuvia.utils.StringUtils;

@Service
public class LoginServiceImpl implements LoginService {

	@Context
	private HttpServletResponse httpServletResponse;

	@Context
	private HttpServletRequest httpServletRequest;

	@Inject
	private DatabaseService databaseService;

	public static final String TEMPORARY_TOKEN_NAME = "cookie.temporary.token.name";
	public static final String ACCESS_TOKEN_NAME = "cookie.access.token.name";
	private static final String ACCESS_TOKEN_DURATION = "cookie.access.token.duration.minutes";
	private static final String REFRESH_TOKEN_DURATION = "cookie.refresh.token.duration.minutes";
	private final static String TEMPORARY_TOKEN_DURATION = "cookie.temporary.token.duration.minutes";
	private static final String COOKIE_SECURE = "cookie.secure";
	private static final String COOKIE_SAME_SITE = "cookie.same.site";
	private static final String COOKIE_HTTP_ONLY = "cookie.http.only";
	private static final String MESSAGE_DIGEST = "SHA-256";
	private static final String SAME_SITE_ATTRIBUTE = "SameSite";
	private static final String COOKIE_PATH = "cookie.path";
	private static final String TEMPORARY_TOKEN_LENGTH = "cookie.temporary.token.length";
	private final String USE_MFA_HEADER = "Use-Mfa";
	private final String EXPOSE_HEADER = "Access-Control-Expose-Headers";

	private static final String DUMMY_HASH = BCrypt.withDefaults().hashToString(12, "dummy-password".toCharArray());

	@Override
	public void login(LoginDTO loginDTO) {

		DatabaseParameter databaseParameter = DatabaseParameter.valueOf(new DatabaseFilter[] {
				DatabaseFilter.valueOf("username", loginDTO.getUsername()), DatabaseFilter.valueOf("active", "true") });

		AppUser appUser = this.databaseService.findAll(databaseParameter, AppUser.class).stream().findFirst()
				.orElse(null);

		String hash = appUser != null ? appUser.getPassword() : DUMMY_HASH;
		boolean verified = BCrypt.verifyer().verify(loginDTO.getPassword().getBytes(StandardCharsets.UTF_8),
				hash.getBytes()).verified;

		if (appUser == null || !verified) {
			throw new WrongLoginException();
		}

		SystemConfigurationDTO systemConfigurationDTO = getCurrentConfiguration();
		Token token = createToken(appUser, systemConfigurationDTO.getUseMfa());
		Token tokenInserted = this.databaseService.save(token);

		Integer cookieDuration = cookieDuration(systemConfigurationDTO.getUseMfa());

		Cookie accessTokenCookie = createCookie(StaticData.appProperties
				.getProperty(systemConfigurationDTO.getUseMfa() ? TEMPORARY_TOKEN_NAME : ACCESS_TOKEN_NAME).toString(),
				tokenInserted.getAccessToken(), cookieDuration);

		if (systemConfigurationDTO.getUseMfa()) {

			Smtp smtp = this.databaseService.findById(systemConfigurationDTO.getSmtpId(), Smtp.class);
			new Thread(() -> {
				new SendMailServiceImpl().sendMail(smtp, appUser.getEmail(), systemConfigurationDTO.getMfaMailSubject(),
						systemConfigurationDTO.getMfaMailBody().replace(SystemConfigurationServiceImpl.CODE_TO_REPLACE,
								tokenInserted.getTemporaryCode()));
			}).start();
		}

		this.httpServletResponse.addCookie(accessTokenCookie);
		this.httpServletResponse.addHeader(EXPOSE_HEADER, USE_MFA_HEADER);
		if (systemConfigurationDTO.getUseMfa())
			this.httpServletResponse.addHeader(USE_MFA_HEADER, "true");
		else
			this.httpServletResponse.addHeader(USE_MFA_HEADER, "false");

	}

	public static Integer cookieDuration(Boolean useMfa) {

		if (useMfa)
			return temporaryTokenMinutes() * 60;
		else
			return refreshhTokenMinutes() * 60;
	}

	private static Token createToken(AppUser appUser, Boolean useMfa) {

		Integer accessTokenMinutes = accessTokenMinutes();
		Integer refreshhTokenMinutes = refreshhTokenMinutes();
		Integer temporaryDuration = temporaryTokenMinutes();

		Token token = new Token();
		LocalDateTime now = LocalDateTime.now();
		token.setAccessToken(generateToken());

		if (useMfa) {

			if (StringUtils.isNull(appUser.getEmail()))
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "userHasNoMail", appUser.getUsername());

			token.setType(TokenType.TEMPORARY);
			token.setAccessTokenExipires(now.plus(temporaryDuration, ChronoUnit.MINUTES));

			String randomCode = randomCode();
			token.setTemporaryCode(randomCode);
		} else {
			token.setType(TokenType.PERMANENT);
			token.setRefreshToken(generateToken());
			token.setRefreshTokenExipires(now.plus(refreshhTokenMinutes, ChronoUnit.MINUTES));
			token.setAccessTokenExipires(now.plus(accessTokenMinutes, ChronoUnit.MINUTES));
		}

		token.setAppUser(appUser);

		return token;
	}

	private static String randomCode() {
		Integer length = Integer.valueOf(StaticData.appProperties.getProperty(TEMPORARY_TOKEN_LENGTH));
		StringBuilder code = new StringBuilder();
		for (int i = 0; i < length; i++)
			code.append(new SecureRandom().nextInt(10));
		return code.toString();
	}

	private static SystemConfigurationDTO getCurrentConfiguration() {

		if (StaticData.systemConfigurations.isEmpty())
			return new SystemConfigurationDTO();

		return StaticData.systemConfigurations.getFirst();
	}

	public static Integer accessTokenMinutes() {
		return Integer.valueOf(StaticData.appProperties.get(ACCESS_TOKEN_DURATION).toString());
	}

	public static Integer refreshhTokenMinutes() {
		return Integer.valueOf(StaticData.appProperties.get(REFRESH_TOKEN_DURATION).toString());
	}

	public static Integer temporaryTokenMinutes() {
		return Integer.valueOf(StaticData.appProperties.get(TEMPORARY_TOKEN_DURATION).toString());
	}

	public static String generateToken() {
		try {
			byte[] bytes = new byte[96];
			new SecureRandom().nextBytes(bytes);
			String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
			String tokenHash = HexFormat.of().formatHex(
					MessageDigest.getInstance(MESSAGE_DIGEST).digest(token.getBytes(StandardCharsets.UTF_8)));
			return tokenHash;
		} catch (NoSuchAlgorithmException e) {
			throw new WebApplicationException(e);
		}
	}

	public static Cookie createCookie(String name, String value, Integer expires) {
		Cookie cookie = new Cookie(name, value);
		cookie.setMaxAge(expires);
		cookie.setSecure(Boolean.valueOf(StaticData.appProperties.getProperty(COOKIE_SECURE)));
		cookie.setHttpOnly(Boolean.valueOf(StaticData.appProperties.getProperty(COOKIE_HTTP_ONLY)));
		cookie.setAttribute(SAME_SITE_ATTRIBUTE, StaticData.appProperties.getProperty(COOKIE_SAME_SITE));
		cookie.setPath(StaticData.appProperties.getProperty(COOKIE_PATH));
		return cookie;
	}

	@Override
	public void logout() {
		if (httpServletRequest != null) {
			if (this.httpServletRequest.getAttribute(CustomContainerRequestFilter.TOKEN_ID) != null) {
				try {
					UUID uuid = (UUID) this.httpServletRequest.getAttribute(CustomContainerRequestFilter.TOKEN_ID);
					Token token = this.databaseService.findById(uuid, Token.class);
					token.setActive(false);
					this.databaseService.save(token);
				} catch (Exception e) {

				}
			}
		}
		httpServletResponse.addCookie(createCookie(StaticData.appProperties.getProperty(ACCESS_TOKEN_NAME), null, 0));

	}

	@Override
	public void getLoginCode(LoginCodeDTO loginCodeDTO) {

		SystemConfigurationDTO configurationDTO = getCurrentConfiguration();

		if (!configurationDTO.getUseMfa())
			throw new UnAuthorizedException();

		if (this.httpServletRequest.getCookies() == null) {
			throw new UnAuthorizedException();
		}
		List<Cookie> cookies = Arrays.asList(this.httpServletRequest.getCookies());

		String tokenName = StaticData.appProperties.getProperty(TEMPORARY_TOKEN_NAME);

		String cookieValue = cookies.stream().filter(a -> StringUtils.hasText(a.getName()))
				.filter(a -> a.getName().equals(tokenName)).findFirst().orElseThrow(() -> new UnAuthorizedException())
				.getValue();

		if (!StringUtils.hasText(cookieValue))
			throw new UnAuthorizedException();

		DatabaseParameter databaseParameter = DatabaseParameter
				.singleFilter(DatabaseFilter.valueOf("accessToken", cookieValue));

		List<Token> tokens = this.databaseService.findAll(databaseParameter, Token.class);

		if (tokens.isEmpty())
			throw new UnAuthorizedException();

		Token token = tokens.getFirst();

		if (!token.getType().equals(TokenType.TEMPORARY))
			throw new UnAuthorizedException();

		if (!token.getActive())
			throw new UnAuthorizedException();

		if (LocalDateTime.now().isAfter(token.getAccessTokenExipires()))
			throw new UnAuthorizedException();

		databaseParameter = DatabaseParameter.singleFilter(DatabaseFilter.valueOf("token", token.getId().toString()));

		TokenCount tokenCount = this.databaseService.findAll(databaseParameter, TokenCount.class).stream().findFirst()
				.orElse(new TokenCount(null, token, 0));
		tokenCount.setCount(tokenCount.getCount() + 1);

		if (configurationDTO.getMaxCount() < tokenCount.getCount()) {
			token.setActive(false);
			this.databaseService.save(token);
			throw new UnAuthorizedException();
		}
		this.databaseService.save(tokenCount);
		if (!token.getTemporaryCode().equals(loginCodeDTO.getCode()))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "wrongLoginCode", loginCodeDTO.getCode());

		Token accessToken = createToken(token.getAppUser(), false);
		Token createAccressToken = this.databaseService.save(accessToken);
		token.setActive(false);
		this.databaseService.save(token);

		this.httpServletResponse.addCookie(createCookie(tokenName, null, 0));
		this.httpServletResponse.addCookie(createCookie(StaticData.appProperties.getProperty(ACCESS_TOKEN_NAME),
				createAccressToken.getAccessToken(), cookieDuration(false)));

	}

}
