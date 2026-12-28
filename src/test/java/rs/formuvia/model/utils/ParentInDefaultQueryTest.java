package rs.formuvia.model.utils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;

import rs.formuvia.exceptions.CommonException;
import rs.formuvia.model.dto.ModelColumnDTO;
import rs.formuvia.model.entity.Model;
import rs.formuvia.model.enums.ModelType;

/**
 * The default value query of a subtable may ask for the record it belongs to with :parent (the value date of an entry
 * is the date of its order); no other parameter is known, and a table without a parent table has no :parent.
 */
class ParentInDefaultQueryTest {

	private static final String DATE_OF_ORDER = "select document_date from journal_order where id = :parent";

	@Test
	void aSubtableMayUseTheParent() {
		assertDoesNotThrow(() -> check(DATE_OF_ORDER, ModelType.TABLE));
	}

	@Test
	void aQueryWithoutParametersIsAllowedEverywhere() {
		assertDoesNotThrow(() -> check("select now()::date", ModelType.MENU));
		assertDoesNotThrow(() -> check("select current_date", ModelType.TABLE));
	}

	@Test
	void aTableThatIsNotASubtableHasNoParent() {
		refused("parentNotAllowInDefaultQuery", DATE_OF_ORDER, ModelType.MENU);
	}

	@Test
	void anyOtherParameterIsRefused() {
		refused("onlyParentParameterAllowInDefaultQuery", "select name from partner where id = :partner",
				ModelType.TABLE);
		refused("onlyParentParameterAllowInDefaultQuery",
				"select document_date from journal_order where id = :parent and code = :code", ModelType.TABLE);
	}

	@Test
	void theParentMayBeUsedMoreThanOnce() {
		assertDoesNotThrow(() -> check("select coalesce((select max(value_date) from entry where parent = :parent), "
				+ "(select document_date from journal_order where id = :parent))", ModelType.TABLE));
	}

	private static void refused(String key, String query, ModelType parentType) {
		CommonException refusal = assertThrows(CommonException.class, () -> check(query, parentType));
		assertEquals(key, refusal.getInMessage());
	}

	private static void check(String query, ModelType parentType) throws Throwable {
		Model parent = new Model();
		parent.setType(parentType);
		Model model = new Model();
		model.setType(ModelType.TABLE);
		model.setParent(parent);
		UpdateColumnModel update = new UpdateColumnModel(new ModelColumnDTO(), false);
		Method method = UpdateColumnModel.class.getDeclaredMethod("checkParentInDefaultQuery", String.class,
				Model.class);
		method.setAccessible(true);
		try {
			method.invoke(update, query, model);
		} catch (InvocationTargetException e) {
			throw e.getCause();
		}
	}

}
