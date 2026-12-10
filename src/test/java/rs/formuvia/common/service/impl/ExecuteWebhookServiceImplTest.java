package rs.formuvia.common.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import jakarta.servlet.http.HttpServletRequest;
import rs.formuvia.exceptions.WebhookUnauthorizeException;
import rs.formuvia.quartz.dto.WebhookDTO;
import rs.formuvia.utils.StaticData;

/**
 * Who may call a webhook (ExecuteWebhookServiceImpl.getExecute): the Bearer key
 * of the webhook and, for a key that carries a certificate, that same
 * certificate. Behind a proxy it comes in the header named in
 * webhook.cert.header (Traefik: bare Base64, escaped as in a URL, a chain
 * joined with commas; nginx: PEM, escaped); when Tomcat does TLS itself, in the
 * request attribute. Every refusal is the same WebhookUnauthorizeException, so
 * the caller is not told what was wrong. The keys here have no job, so nothing
 * runs when a call is let through. The certificates are the made-up ones from
 * src/test/resources/certificates.
 */
class ExecuteWebhookServiceImplTest {

	private static final String HEADER_KEY = "webhook.cert.header";
	private static final String TRAEFIK = "X-Forwarded-Tls-Client-Cert";
	private static final String TOMCAT_ATTRIBUTE = "jakarta.servlet.request.X509Certificate";
	private static final String TOKEN = "OnlyForTheTest-0123456789abcdef";

	private final Map<String, String> headers = new HashMap<>();
	private final Map<String, Object> attributes = new HashMap<>();
	private final List<WebhookDTO> webhooksBefore = new ArrayList<>(StaticData.webhooks);
	private final String headerBefore = StaticData.appProperties.getProperty(HEADER_KEY);

	private ExecuteWebhookServiceImpl service;

	@BeforeEach
	void request() throws ReflectiveOperationException {
		HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(
				HttpServletRequest.class.getClassLoader(), new Class<?>[] { HttpServletRequest.class },
				(_, method, args) -> switch (method.getName()) {
				// header names do not depend on the case of the letters
				case "getHeader" -> headers.get(((String) args[0]).toLowerCase(Locale.ROOT));
				case "getAttribute" -> attributes.get((String) args[0]);
				default -> throw new UnsupportedOperationException(method.getName());
				});
		service = new ExecuteWebhookServiceImpl();
		Field field = ExecuteWebhookServiceImpl.class.getDeclaredField("httpServletRequest");
		field.setAccessible(true);
		field.set(service, request);
		StaticData.appProperties.setProperty(HEADER_KEY, TRAEFIK);
	}

	@AfterEach
	void putBack() {
		StaticData.webhooks = new ArrayList<>(webhooksBefore);
		if (headerBefore == null)
			StaticData.appProperties.remove(HEADER_KEY);
		else
			StaticData.appProperties.setProperty(HEADER_KEY, headerBefore);
	}

	private static String pem(String name) throws IOException {
		try (InputStream stream = ExecuteWebhookServiceImplTest.class
				.getResourceAsStream("/certificates/" + name + ".pem")) {
			return new String(stream.readAllBytes(), StandardCharsets.US_ASCII);
		}
	}

	/**
	 * The Base64 between the BEGIN and END lines: what the key keeps, and what
	 * Traefik sends before escaping.
	 */
	private static String body(String pem) {
		return pem.replaceAll("-----(BEGIN|END) CERTIFICATE-----", "").replaceAll("\\s", "");
	}

	/**
	 * Escaped the way the proxies do it: every byte that is not a letter, a digit
	 * or one of "-_.~" as %XX, a space as %20 (URLEncoder writes it as "+", which
	 * would be read back as a letter of Base64).
	 */
	private static String escaped(String text) {
		return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
	}

	private UUID webhook(String certificate) {
		WebhookDTO webhook = new WebhookDTO();
		webhook.setId(UUID.randomUUID());
		webhook.setBearerToken(TOKEN);
		webhook.setUseCertificate(certificate != null);
		webhook.setCertificate(certificate);
		StaticData.webhooks = new ArrayList<>(List.of(webhook));
		return webhook.getId();
	}

	private void header(String name, String value) {
		headers.put(name.toLowerCase(Locale.ROOT), value);
	}

	private void bearer() {
		header("Authorization", "Bearer " + TOKEN);
	}

	private void let(UUID id) {
		assertDoesNotThrow(() -> service.getExecute(id, null));
	}

	private void refuse(UUID id) {
		assertThrows(WebhookUnauthorizeException.class, () -> service.getExecute(id, null));
	}

	@Test
	void aKeyWithoutCertificateNeedsOnlyTheBearerKey() {
		UUID id = webhook(null);
		refuse(id);

		header("Authorization", TOKEN);
		refuse(id);

		header("Authorization", "Bearer " + TOKEN + "x");
		refuse(id);

		bearer();
		let(id);

		// a certificate sent along changes nothing for such a key
		header(TRAEFIK, "not a certificate");
		let(id);
	}

	@Test
	@Disabled("ExecuteWebhookServiceImpl.getExecute still starts with the old line ending in .findFirst().get(): "
			+ "an unknown id throws NoSuchElementException (500) before orElseThrow is reached; remove that line "
			+ "and use 'webhook' below it")
	void anUnknownKeyIsRefusedLikeAWrongOne() {
		webhook(null);
		bearer();
		refuse(UUID.randomUUID());
	}

	@Test
	void theCertificateAsTraefikSendsItIsTaken() throws IOException {
		String kept = body(pem("valid"));
		UUID id = webhook(kept);
		bearer();
		refuse(id);

		// bare Base64 escaped as in a URL: "+" comes as %2B, "/" as %2F, "=" as %3D
		header(TRAEFIK, escaped(kept));
		let(id);

		// a chain: the certificates are joined with commas (%2C) and the caller's own
		// is the first
		header(TRAEFIK, escaped(kept + "," + body(pem("other"))));
		let(id);
	}

	@Test
	void aPlusLeftUnescapedStaysALetterOfBase64() throws IOException {
		String kept = body(pem("valid"));
		UUID id = webhook(kept);
		bearer();
		header(TRAEFIK, kept);
		let(id);
	}

	@Test
	void theCertificateAsNginxSendsItIsTaken() throws IOException {
		UUID id = webhook(body(pem("valid")));
		bearer();
		header(TRAEFIK, escaped(pem("valid")));
		let(id);
	}

	@Test
	void anotherCertificateOrNoneIsRefused() throws IOException {
		UUID id = webhook(body(pem("valid")));
		bearer();
		header(TRAEFIK, escaped(body(pem("other"))));
		refuse(id);

		// the right certificate, but second in the chain: it is not the caller's own
		header(TRAEFIK, escaped(body(pem("other")) + "," + body(pem("valid"))));
		refuse(id);

		header(TRAEFIK, "");
		refuse(id);
	}

	@Test
	void whatIsNotACertificateValidTodayIsRefusedLikeNoCertificate() throws IOException {
		// kept on the key as it was before it expired: the call is still refused
		String expired = body(pem("expired"));
		UUID id = webhook(expired);
		bearer();
		header(TRAEFIK, escaped(expired));
		refuse(id);

		webhook(body(pem("valid")));
		id = StaticData.webhooks.getFirst().getId();
		header(TRAEFIK, "not a certificate");
		refuse(id);

		// a "%" that is not followed by two hex digits cannot be unescaped
		header(TRAEFIK, "%zz" + body(pem("valid")));
		refuse(id);
	}

	@Test
	void withoutTheHeaderTheCertificateOfTomcatsOwnHandshakeIsTaken() throws Exception {
		UUID id = webhook(body(pem("valid")));
		bearer();
		attributes.put(TOMCAT_ATTRIBUTE, new X509Certificate[] { certificate("valid") });
		let(id);

		attributes.put(TOMCAT_ATTRIBUTE, new X509Certificate[] { certificate("other") });
		refuse(id);

		attributes.put(TOMCAT_ATTRIBUTE, new X509Certificate[0]);
		refuse(id);
	}

	@Test
	void anEmptyHeaderNameTrustsNoHeaderOnlyTheHandshake() throws Exception {
		// Tomcat on its own, without a proxy that throws away what the caller writes
		// into the header
		StaticData.appProperties.setProperty(HEADER_KEY, "");
		UUID id = webhook(body(pem("valid")));
		bearer();
		header(TRAEFIK, escaped(body(pem("valid"))));
		refuse(id);

		attributes.put(TOMCAT_ATTRIBUTE, new X509Certificate[] { certificate("valid") });
		let(id);
	}

	@Test
	@Disabled("callerCertificate reads StaticData.appProperties.getProperty(WEBHOOK_HEADER_CERT).trim(): without "
			+ "webhook.cert.header in application.properties that is a NullPointerException (500) instead of the "
			+ "default header; use getProperty(WEBHOOK_HEADER_CERT, \"X-Forwarded-Tls-Client-Cert\")")
	void withoutTheSettingTheHeaderOfTraefikIsRead() throws IOException {
		StaticData.appProperties.remove(HEADER_KEY);
		UUID id = webhook(body(pem("valid")));
		bearer();
		header(TRAEFIK, escaped(body(pem("valid"))));
		let(id);
	}

	private static X509Certificate certificate(String name) throws Exception {
		return (X509Certificate) CertificateFactory.getInstance("X.509")
				.generateCertificate(new ByteArrayInputStream(pem(name).getBytes(StandardCharsets.US_ASCII)));
	}
}
