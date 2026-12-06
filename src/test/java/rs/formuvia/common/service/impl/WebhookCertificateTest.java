package rs.formuvia.common.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import rs.formuvia.exceptions.CommonException;

/**
 * The certificate a webhook key carries (WebhookServiceImpl.readCertificate): it is taken as PEM or as bare Base64,
 * read as one X.509 certificate valid today, and kept as Base64 of its DER bytes whatever form it came in. The
 * certificates in src/test/resources/certificates are made up (keytool, CN=Formuvia Test ..., O=Example): one valid
 * for a hundred years, one that expired in 2020 and one that is valid only from 2090.
 */
class WebhookCertificateTest {

	private static String pem(String name) throws IOException {
		try (InputStream stream = WebhookCertificateTest.class.getResourceAsStream("/certificates/" + name + ".pem")) {
			return new String(stream.readAllBytes(), StandardCharsets.US_ASCII);
		}
	}

	/** The Base64 between the BEGIN and END lines, without line breaks: what the server keeps. */
	private static String body(String pem) {
		return pem.replaceAll("-----(BEGIN|END) CERTIFICATE-----", "").replaceAll("\\s", "");
	}

	private static String refusal(String text) {
		return assertThrows(CommonException.class, () -> WebhookServiceImpl.readCertificate(text)).getInMessage();
	}

	@Test
	void aPemCertificateIsKeptAsBase64OfItsBytes() throws IOException {
		String pem = pem("valid");
		assertEquals(body(pem), WebhookServiceImpl.readCertificate(pem));
	}

	@Test
	void bareBase64AndWindowsLineEndsGiveTheSameCertificate() throws IOException {
		String pem = pem("valid");
		String kept = body(pem);
		assertEquals(kept, WebhookServiceImpl.readCertificate(kept));
		assertEquals(kept, WebhookServiceImpl.readCertificate(pem.replace("\n", "\r\n")));
		assertEquals(kept, WebhookServiceImpl.readCertificate("  " + pem + "\n\n"));
	}

	@Test
	void anExpiredCertificateOrOneNotValidYetIsRefused() throws IOException {
		assertEquals("certificateExpired", refusal(pem("expired")));
		assertEquals("certificateExpired", refusal(pem("future")));
	}

	@Test
	void aPrivateKeyIsNeverTaken() {
		// only the words matter, so no real key is needed here
		assertEquals("certificatePrivateKey", refusal("-----BEGIN PRIVATE KEY-----\nMIGHAgEAMBMG\n-----END PRIVATE KEY-----"));
		assertEquals("certificatePrivateKey", refusal("-----BEGIN EC PRIVATE KEY-----\nMHcCAQEE\n-----END EC PRIVATE KEY-----"));
	}

	@Test
	void textThatIsNotBase64IsRefused() {
		assertEquals("certificateNotBase64", refusal("this is not a certificate!"));
	}

	@Test
	void base64ThatIsNotACertificateIsRefused() {
		assertEquals("certificateNotValid",
				refusal(Base64.getEncoder().encodeToString("Formuvia".getBytes(StandardCharsets.US_ASCII))));
	}

	@Test
	void twoCertificatesOneAfterTheOtherAreRefused() throws IOException {
		String pem = pem("valid");
		assertEquals("certificateNotValid", refusal(pem + pem));
	}
}
