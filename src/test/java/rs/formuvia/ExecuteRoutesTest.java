package rs.formuvia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import jakarta.annotation.security.RolesAllowed;
import jakarta.ws.rs.Path;
import rs.formuvia.utils.ApiRoute;

/**
 * CustomContainerRequestFilter lets every path that starts with /execute/ through without a session: those calls prove
 * themselves with a key (and maybe a certificate) instead. So a new route under /execute/ is public the moment it is
 * added. This test holds the list of such routes, and a new one fails it until someone checks that the endpoint asks
 * for its key (ExecuteWebhookServiceImpl.checkTokenAndCertitifcate) and adds it here.
 */
class ExecuteRoutesTest {

	private static final String EXECUTE_PREFIX = "/execute/";

	/** The routes reached without a session, each one checking its key before it does anything. */
	private static final Set<String> CHECKED_FOR_THE_KEY = new TreeSet<>(
			Set.of(ApiRoute.webhookExecute, ApiRoute.webhookExecuteProcesses, ApiRoute.executeRestApi,
					ApiRoute.executeRestApiWithId));

	private static List<Method> executeEndpoints() {
		List<Method> found = new ArrayList<>();
		for (Class<?> controller : new Reflections(Formuvia.PACKAGE_NAME).getTypesAnnotatedWith(Path.class))
			for (Method method : controller.getDeclaredMethods())
				if (method.isAnnotationPresent(Path.class)
						&& method.getAnnotation(Path.class).value().startsWith(EXECUTE_PREFIX))
					found.add(method);
		return found;
	}

	@Test
	void everyRouteWithoutASessionIsOneThatChecksItsKey() {
		Set<String> routes = new TreeSet<>();
		for (Method method : executeEndpoints())
			routes.add(method.getAnnotation(Path.class).value());

		assertEquals(CHECKED_FOR_THE_KEY, routes, "A route under " + EXECUTE_PREFIX
				+ " is reached without a session. Make sure it checks its key, then add it to CHECKED_FOR_THE_KEY");
	}

	@Test
	void noRouteWithoutASessionAsksForARole() {
		List<String> withRole = executeEndpoints().stream().filter(m -> m.isAnnotationPresent(RolesAllowed.class))
				.map(m -> m.getDeclaringClass().getSimpleName() + "." + m.getName()).toList();

		assertTrue(withRole.isEmpty(), "No user is logged in on these calls, so a role can never be there: " + withRole);
	}

	@Test
	void noOtherRouteStartsLikeAPublicOne() {
		List<String> other = new ArrayList<>();
		for (var field : ApiRoute.class.getFields())
			try {
				if (field.get(null) instanceof String route && route.startsWith(EXECUTE_PREFIX)
						&& !CHECKED_FOR_THE_KEY.contains(route))
					other.add(field.getName() + " = " + route);
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}

		assertTrue(other.isEmpty(), "These routes would be public without a key check: " + other);
	}
}
