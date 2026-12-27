package rs.formuvia.common.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import rs.formuvia.administration.entity.AppUser;
import rs.formuvia.administration.entity.Smtp;
import rs.formuvia.administration.utils.UpdateAppUser;
import rs.formuvia.common.enums.SmtpSecurity;
import rs.formuvia.common.dto.LoginCodeDTO;
import rs.formuvia.common.dto.LoginDTO;
import rs.formuvia.common.dto.SystemConfigurationDTO;
import rs.formuvia.common.entity.SystemConfiguration;
import rs.formuvia.common.entity.Token;
import rs.formuvia.common.entity.TokenCount;
import rs.formuvia.common.enums.TokenType;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.NotNullException;
import rs.formuvia.exceptions.UnAuthorizedException;
import rs.formuvia.exceptions.WrongLoginException;
import rs.formuvia.utils.ApiRoute;
import rs.formuvia.utils.CustomContainerRequestFilter;
import rs.formuvia.utils.StaticData;

/** Signing in with the password alone, and with a code sent by mail after it. */
class LoginWithCodeTest {

	private static final String ACCESS = "access_test";
	private static final String TEMPORARY = "temporary_test";

	private final LoginServiceImpl login = new LoginServiceImpl();
	private final SystemConfigurationServiceImpl settings = new SystemConfigurationServiceImpl();
	private final AppUser user = new AppUser();
	private final Smtp smtp = new Smtp();
	private final List<Token> tokens = new ArrayList<>();
	private final List<SystemConfiguration> saved = new ArrayList<>();
	private final List<TokenCount> counts = new ArrayList<>();
	private final Map<String, String> headers = new HashMap<>();
	private final List<Cookie> answered = new ArrayList<>();
	private final BlockingQueue<String> mails = new LinkedBlockingQueue<>();
	private Cookie[] sent;

	private Properties propertiesBefore;
	private List<SystemConfigurationDTO> configurationBefore;

	@BeforeEach
	void setUp() throws Exception {
		propertiesBefore = (Properties) StaticData.appProperties.clone();
		configurationBefore = StaticData.systemConfigurations;
		StaticData.appProperties.putAll(Map.of("cookie.access.token.name", ACCESS, "cookie.temporary.token.name",
				TEMPORARY, "cookie.temporary.token.length", "8", "cookie.temporary.token.duration.minutes", "5",
				"cookie.access.token.duration.minutes", "10", "cookie.refresh.token.duration.minutes", "60",
				"cookie.secure", "true", "cookie.http.only", "true", "cookie.same.site", "Strict", "cookie.path", "/"));
		StaticData.classFields.computeIfAbsent(SystemConfigurationDTO.class,
				type -> new ArrayList<>(Arrays.asList(type.getDeclaredFields())));

		user.setId(UUID.randomUUID());
		user.setUsername("ana");
		user.setEmail("ana@example.com");
		user.setPassword(UpdateAppUser.convertPasswordToHash("secret"));
		smtp.setId(UUID.randomUUID());

		Object database = proxy(DatabaseService.class, (method, args) -> switch (method) {
		case "findAll" -> args[1] == AppUser.class ? List.of(user)
				: args[1] == TokenCount.class ? List.copyOf(counts) : args[1] == Token.class ? tokens.stream().filter(a -> sent[0].getValue().equals(a.getAccessToken())).toList()
						: List.copyOf(saved);
		case "findById" -> smtp;
		case "save" -> save(args[0]);
		default -> throw new UnsupportedOperationException(method);
		});
		set(login, "databaseService", database);
		set(settings, "databaseService", database);
		set(login, "httpServletResponse", proxy(HttpServletResponse.class, (method, args) -> {
			if (method.equals("addCookie"))
				answered.add((Cookie) args[0]);
			else
				headers.put((String) args[0], (String) args[1]);
			return null;
		}));
		set(login, "httpServletRequest", proxy(HttpServletRequest.class, (_, _) -> sent));
	}

	@AfterEach
	void putBack() {
		StaticData.appProperties.clear();
		StaticData.appProperties.putAll(propertiesBefore);
		StaticData.systemConfigurations = configurationBefore;
	}

	@Test
	void withoutTheSettingThePasswordIsEnough() {
		askForCode(false);
		login.login(typed("secret"));

		assertEquals(TokenType.PERMANENT, tokens.getFirst().getType());
		assertNotNull(tokens.getFirst().getRefreshToken());
		assertNull(tokens.getFirst().getTemporaryCode());
		assertEquals(60 * 60, cookie(ACCESS).getMaxAge());
		assertTrue(mails.isEmpty());
		assertEquals("false", headers.get("Use-Mfa"));
	}

	@Test
	void anInstallationWithoutSavedSettingsAsksForNoCode() {
		StaticData.systemConfigurations = List.of();
		login.login(typed("secret"));
		assertEquals(TokenType.PERMANENT, tokens.getFirst().getType());
	}

	@Test
	void withTheSettingTheCodeGoesByMailAndNoSessionStarts() throws Exception {
		try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			smtp.setHost(server.getInetAddress().getHostAddress());
			smtp.setPort(server.getLocalPort());
			smtp.setSender("formuvia@example.com");
			smtp.setAuth(false);
			smtp.setSmtpSecurity(SmtpSecurity.NONE);
			Thread.ofVirtual().start(() -> takeMail(server));
			codeGoesByMailAndNoSessionStarts();
		}
	}

	private void codeGoesByMailAndNoSessionStarts() throws Exception {
		askForCode(true);
		login.login(typed("secret"));

		Token token = tokens.getFirst();
		assertEquals(TokenType.TEMPORARY, token.getType());
		assertTrue(token.getTemporaryCode().matches("\\d{8}"), token.getTemporaryCode());
		assertNull(token.getRefreshToken());
		assertEquals(5 * 60, cookie(TEMPORARY).getMaxAge());
		assertTrue(cookie(TEMPORARY).isHttpOnly());
		assertTrue(answered.stream().noneMatch(a -> a.getName().equals(ACCESS)));

		// the client reads the header from another origin, so it has to be exposed as well
		assertEquals(Map.of("Use-Mfa", "true", "Access-Control-Expose-Headers", "Use-Mfa"), headers);

		String mail = mails.poll(10, TimeUnit.SECONDS);
		assertNotNull(mail, "the mail was not sent");
		assertTrue(mail.contains("To: ana@example.com"), mail);
		assertTrue(mail.contains("<p>" + token.getTemporaryCode() + "</p>"), mail);
	}

	@Test
	void aWrongPasswordSendsNoCode() {
		askForCode(true);
		assertThrows(WrongLoginException.class, () -> login.login(typed("guess")));
		assertTrue(tokens.isEmpty() && mails.isEmpty() && answered.isEmpty());
	}

	@Test
	void aUserWithoutAMailAddressIsToldSo() {
		askForCode(true);
		user.setEmail(null);
		CommonException exception = assertThrows(CommonException.class,
				() -> login.login(typed("secret")));
		assertEquals("userHasNoMail", exception.getInMessage());
		assertTrue(tokens.isEmpty() && answered.isEmpty());
	}

	@Test
	void theRightCodeStartsTheSession() {
		Token temporary = waitingForCode();
		login.getLoginCode(new LoginCodeDTO(temporary.getTemporaryCode()));

		assertEquals(2, tokens.size());
		assertEquals(TokenType.PERMANENT, tokens.getLast().getType());
		assertNotEquals(temporary.getAccessToken(), tokens.getLast().getAccessToken());
		assertEquals(tokens.getLast().getAccessToken(), cookie(ACCESS).getValue());
		assertEquals(0, cookie(TEMPORARY).getMaxAge());
	}

	@Test
	void afterTheCodeTheSessionLastsAsLongAsWithoutIt() {
		login.getLoginCode(new LoginCodeDTO(waitingForCode().getTemporaryCode()));
		assertEquals(60 * 60, cookie(ACCESS).getMaxAge());
	}

	@Test
	void aCodeWorksOnlyOnce() {
		Token temporary = waitingForCode();
		login.getLoginCode(new LoginCodeDTO(temporary.getTemporaryCode()));
		assertThrows(UnAuthorizedException.class,
				() -> login.getLoginCode(new LoginCodeDTO(temporary.getTemporaryCode())));
	}

	@Test
	void aWrongCodeStartsNothing() {
		waitingForCode();
		assertThrows(CommonException.class, () -> login.getLoginCode(new LoginCodeDTO("no")));
		assertEquals(1, tokens.size());
		assertTrue(answered.isEmpty());
	}

	@Test
	void afterTheLastAllowedAttemptEvenTheRightCodeIsRefused() {
		Token temporary = waitingForCode();
		for (int i = 0; i < 3; i++)
			assertThrows(CommonException.class, () -> login.getLoginCode(new LoginCodeDTO("no")));
		assertThrows(UnAuthorizedException.class,
				() -> login.getLoginCode(new LoginCodeDTO(temporary.getTemporaryCode())));
		assertFalse(temporary.getActive());
	}

	@Test
	void aCodeWhoseTimeHasRunOutIsRefused() {
		Token temporary = waitingForCode();
		temporary.setAccessTokenExipires(LocalDateTime.now().minusSeconds(1));
		assertThrows(UnAuthorizedException.class,
				() -> login.getLoginCode(new LoginCodeDTO(temporary.getTemporaryCode())));
	}

	@Test
	void theCodeIsTakenWithoutASession() throws Exception {
		Field field = CustomContainerRequestFilter.class.getDeclaredField("apiNonAuthorized");
		field.setAccessible(true);
		assertTrue(Arrays.asList((String[]) field.get(new CustomContainerRequestFilter())).contains(ApiRoute.loginCode));
	}

	@Test
	void theSettingsAreSavedWithTheMailServer() {
		SystemConfigurationDTO answer = settings.getSystemConfigurationUpdate(configuration(true));
		assertEquals(smtp.getId(), saved.getFirst().getSmtp().getId());
		assertEquals(smtp.getId(), answer.getSmtpId());
		assertEquals(saved.getFirst().getId(), answer.getId());
		assertNotEquals(answer.getId(), answer.getSmtpId());
	}

	@Test
	void switchedOffTheMailIsCleared() {
		SystemConfigurationDTO first = settings.getSystemConfigurationUpdate(configuration(true));
		first.setUseMfa(false);
		SystemConfigurationDTO answer = settings.getSystemConfigurationUpdate(first);
		assertFalse(answer.getUseMfa());
		assertNull(answer.getSmtpId());
		assertNull(answer.getMfaMailBody());
		assertEquals(1, saved.size());
	}

	@Test
	void withTheCodeOnTheMailHasToBeWhole() {
		SystemConfigurationDTO noServer = configuration(true);
		noServer.setSmtpId(null);
		assertThrows(NotNullException.class, () -> settings.getSystemConfigurationUpdate(noServer));

		SystemConfigurationDTO noAttempts = configuration(true);
		noAttempts.setMaxCount(null);
		assertThrows(NotNullException.class, () -> settings.getSystemConfigurationUpdate(noAttempts));

		SystemConfigurationDTO noCode = configuration(true);
		noCode.setMfaMailBody("<p>hello</p>");
		CommonException exception = assertThrows(CommonException.class,
				() -> settings.getSystemConfigurationUpdate(noCode));
		assertEquals("mfaMailBodyMustContainsCode", exception.getInMessage());
		assertTrue(saved.isEmpty());
	}

	@Test
	void thereIsOnlyEverOneRecordOfSettings() {
		settings.getSystemConfigurationUpdate(configuration(true));
		settings.getSystemConfigurationUpdate(configuration(true));
		assertEquals(1, saved.size());
	}

	private SystemConfigurationDTO configuration(boolean useMfa) {
		return new SystemConfigurationDTO(null, useMfa, smtp.getId(), "Code", "<p>#CODE#</p>", 3);
	}

	private void askForCode(boolean useMfa) {
		StaticData.systemConfigurations = List.of(configuration(useMfa));
	}

	/** The password was right; the browser now holds the temporary cookie. */
	private Token waitingForCode() {
		askForCode(true);
		login.login(typed("secret"));
		sent = new Cookie[] { cookie(TEMPORARY) };
		answered.clear();
		return tokens.getFirst();
	}

	/** A mail server on this computer that takes one mail. */
	private void takeMail(ServerSocket server) {
		try (Socket socket = server.accept();
				BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
				PrintStream out = new PrintStream(socket.getOutputStream(), true)) {
			out.print("220 test\r\n");
			for (String line = in.readLine(); line != null; line = in.readLine()) {
				if (line.equals("DATA")) {
					out.print("354 go on\r\n");
					StringBuilder mail = new StringBuilder();
					for (line = in.readLine(); !line.equals("."); line = in.readLine())
						mail.append(line).append('\n');
					mails.add(mail.toString());
				}
				out.print("250 ok\r\n");
				if (line.equals("QUIT"))
					return;
			}
		} catch (IOException e) {
			mails.add("the mail server of the test failed: " + e);
		}
	}

	private static LoginDTO typed(String password) {
		LoginDTO loginDTO = new LoginDTO();
		loginDTO.setUsername("ana");
		loginDTO.setPassword(password);
		return loginDTO;
	}

	private Cookie cookie(String name) {
		return answered.stream().filter(a -> a.getName().equals(name)).findFirst().orElseThrow();
	}

	private Object save(Object entity) {
		if (entity instanceof Token token && token.getId() == null) {
			token.setId(UUID.randomUUID());
			tokens.add(token);
		}
		if (entity instanceof TokenCount count && count.getId() == null) {
			count.setId(UUID.randomUUID());
			counts.add(count);
		}
		if (entity instanceof SystemConfiguration configuration && configuration.getId() == null) {
			// a copy, as the database would give back
			configuration.setId(UUID.randomUUID());
			saved.add(new SystemConfiguration(configuration.getId(), configuration.getUseMfa(), configuration.getSmtp(),
					configuration.getMfaMailSubject(), configuration.getMfaMailBody(), configuration.getMaxCount()));
		}
		return entity;
	}

	private interface Answer {
		Object to(String method, Object[] args);
	}

	private static Object proxy(Class<?> type, Answer answer) {
		return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type },
				(_, method, args) -> answer.to(method.getName(), args));
	}

	private static void set(Object target, String name, Object value) throws Exception {
		Field field = target.getClass().getDeclaredField(name);
		field.setAccessible(true);
		field.set(target, value);
	}

}
