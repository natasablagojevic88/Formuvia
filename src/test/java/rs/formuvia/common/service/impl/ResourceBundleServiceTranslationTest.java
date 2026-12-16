package rs.formuvia.common.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rs.formuvia.common.dto.TranslationDTO;
import rs.formuvia.utils.StaticData;

/**
 * Where a text comes from: a translation kept in the database wins over the
 * texts shipped with the application, and a language left empty there is taken
 * from them. Without a request the language is default.language, so each test
 * sets it; the translations are put straight into StaticData.mapTranslation (by
 * key), as the start of the application and DatabaseListenJob put them, and
 * nothing reaches a database.
 */
class ResourceBundleServiceTranslationTest {

	private static final String DEFAULT_LANGUAGE = "default.language";

	private Object languageBefore;
	private Map<String, TranslationDTO> translationsBefore;

	@BeforeEach
	void keep() {
		languageBefore = StaticData.appProperties.get(DEFAULT_LANGUAGE);
		translationsBefore = StaticData.mapTranslation;
		StaticData.mapTranslation = new ConcurrentHashMap<>();
	}

	@AfterEach
	void restore() {
		if (languageBefore == null)
			StaticData.appProperties.remove(DEFAULT_LANGUAGE);
		else
			StaticData.appProperties.put(DEFAULT_LANGUAGE, languageBefore);
		StaticData.mapTranslation = translationsBefore;
	}

	private static void translation(String code, String eng, String srLatn, String srCyr) {
		TranslationDTO translation = new TranslationDTO();
		translation.setCode(code);
		translation.setEng(eng);
		translation.setSrLatn(srLatn);
		translation.setSrCyr(srCyr);
		StaticData.mapTranslation.put(code, translation);
	}

	private static String text(String language, String key) {
		StaticData.appProperties.put(DEFAULT_LANGUAGE, language);
		return new ResourceBundleServiceImpl().getText(key);
	}

	@Test
	void withoutATranslationInTheDatabaseTheShippedTextIsUsed() {
		assertEquals("Mail servers", text("en-US", "menu.smtp"));
		assertEquals("Serveri za poštu", text("sr-Latn-RS", "menu.smtp"));
	}

	@Test
	void aTranslationInTheDatabaseWinsOverTheShippedText() {
		translation("menu.smtp", "Outgoing mail", "Odlazna pošta", null);
		assertEquals("Outgoing mail", text("en-US", "menu.smtp"));
		assertEquals("Odlazna pošta", text("sr-Latn-RS", "menu.smtp"));
	}

	@Test
	void aLanguageLeftEmptyIsTakenFromTheShippedText() {
		translation("menu.smtp", "Outgoing mail", null, "   ");
		assertEquals("Serveri za poštu", text("sr-Latn-RS", "menu.smtp"));
		assertEquals("Сервери за пошту",
				text("sr-RS", "menu.smtp"));
	}

	@Test
	void aNameOfTheUsersOwnTableIsTranslatedFromTheDatabase() {
		translation("Faktura", "Invoice", "Faktura", "Фактура");
		assertEquals("Invoice", text("en-US", "Faktura"));
		assertEquals("Faktura", text("sr-Latn-RS", "Faktura"));
	}

	@Test
	void aKeyTranslatedNowhereComesBackAsItIs() {
		translation("Faktura", null, null, null);
		assertEquals("Faktura", text("en-US", "Faktura"));
		assertEquals("Račun", text("en-US", "Račun"));
	}

	@Test
	void cyrillicGetsTheCyrillicText() {
		translation("Faktura", "Invoice", "Faktura", "Фактура");
		assertEquals("Фактура", text("sr-RS", "Faktura"));
	}
}
