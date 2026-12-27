package rs.formuvia.common.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import at.favre.lib.crypto.bcrypt.BCrypt;
import rs.formuvia.administration.entity.AppUser;
import rs.formuvia.administration.utils.UpdateAppUser;
import rs.formuvia.common.dto.ChangePasswordDTO;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.exceptions.CommonException;

/** A user changes the own password only with the current one. */
class ChangePasswordTest {

	private static final String CURRENT = "old-\u0161ifra";

	private final AppUser user = new AppUser();
	private final SessionServiceImpl session = new SessionServiceImpl();
	private int saved;

	@BeforeEach
	void setUp() throws Exception {
		user.setId(UUID.randomUUID());
		user.setPassword(UpdateAppUser.convertPasswordToHash(CURRENT));
		set("databaseService", DatabaseService.class, (method) -> {
			if (method.equals("save"))
				saved++;
			return user;
		});
		set("commonService", CommonService.class, (_) -> user);
	}

	@Test
	void theCurrentPasswordLetsTheNewOneIn() {
		session.changePassword(new ChangePasswordDTO(CURRENT, "new-one", "new-one"));
		assertEquals(1, saved);
		assertTrue(opens("new-one"));
		assertFalse(opens(CURRENT));
	}

	@Test
	void aWrongCurrentPasswordChangesNothing() {
		CommonException exception = assertThrows(CommonException.class,
				() -> session.changePassword(new ChangePasswordDTO("guess", "new-one", "new-one")));
		assertEquals("wrongCurrentPassword", exception.getInMessage());
		assertEquals(0, saved);
		assertTrue(opens(CURRENT));
	}

	@Test
	void theNewPasswordHasToBeRepeated() {
		CommonException exception = assertThrows(CommonException.class,
				() -> session.changePassword(new ChangePasswordDTO(CURRENT, "new-one", "other")));
		assertEquals("passwordsNotEqual", exception.getInMessage());
		assertEquals(0, saved);
	}

	private boolean opens(String password) {
		return BCrypt.verifyer().verify(password.getBytes(StandardCharsets.UTF_8), user.getPassword().getBytes()).verified;
	}

	private interface Answer {
		Object to(String method);
	}

	private void set(String name, Class<?> type, Answer answer) throws Exception {
		Field field = SessionServiceImpl.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(session, Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type },
				(_, method, _) -> answer.to(method.getName())));
	}

}
