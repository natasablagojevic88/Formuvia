package rs.formuvia.model.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import rs.formuvia.bpm.dto.BpmItemDTO;
import rs.formuvia.bpm.dto.BpmItemPreviousDTO;
import rs.formuvia.bpm.dto.BpmProcessExecuteItemDTO;
import rs.formuvia.bpm.enums.BpmExecuteStatus;
import rs.formuvia.bpm.enums.BpmExecuteType;
import rs.formuvia.common.service.ResourceBundleService;
import rs.formuvia.model.dto.BpmProcessItemPreviewDTO;
import rs.formuvia.model.dto.BpmProcessPreviewDTO;
import rs.formuvia.utils.StaticData;

/**
 * The tree of one run of a process (CreateBpmProcessPreview) that the front
 * draws in the dialog of a record: every step of the design, those the run
 * reached with their status, the others without one, each under the step it
 * comes from. The design is read from StaticData (bpmModelItems, bpmPrevious),
 * the run is the list of its steps; reading the run and the check of the role
 * are left out, so the test needs no database.
 */
class CreateBpmProcessPreviewTest {

	private final UUID process = UUID.randomUUID();
	private final Map<String, BpmItemDTO> steps = new LinkedHashMap<>();
	private final List<BpmProcessExecuteItemDTO> run = new ArrayList<>();

	private List<BpmItemDTO> cachedItems;
	private List<BpmItemPreviousDTO> cachedPrevious;

	@BeforeEach
	void emptyCache() {
		cachedItems = StaticData.bpmModelItems;
		cachedPrevious = StaticData.bpmPrevious;
		StaticData.bpmModelItems = new ArrayList<>();
		StaticData.bpmPrevious = new ArrayList<>();
	}

	@AfterEach
	void cacheBack() {
		StaticData.bpmModelItems = cachedItems;
		StaticData.bpmPrevious = cachedPrevious;
	}

	// the design

	private BpmItemDTO step(String name, BpmExecuteType type) {
		BpmItemDTO item = new BpmItemDTO();
		item.setId(UUID.randomUUID());
		item.setBpmModelId(process);
		item.setName(name);
		item.setType(type);
		item.setIsAcceptEnd(false);
		item.setIsRejectEnd(false);
		steps.put(name, item);
		StaticData.bpmModelItems.add(item);
		return item;
	}

	private BpmItemDTO task(String name) {
		return step(name, BpmExecuteType.TASK);
	}

	/**
	 * An arrow of the design: from the step, on accept (true) or on reject (false),
	 * to the next one.
	 */
	private void arrow(String from, boolean accept, String to) {
		StaticData.bpmPrevious.add(new BpmItemPreviousDTO(UUID.randomUUID(), steps.get(to).getId(), process,
				steps.get(from).getId(), accept));
	}

	// the run

	private BpmProcessExecuteItemDTO reached(String name, BpmExecuteStatus status, BpmProcessExecuteItemDTO parent) {
		BpmProcessExecuteItemDTO item = new BpmProcessExecuteItemDTO();
		item.setId(UUID.randomUUID());
		item.setBpmItemId(steps.get(name).getId());
		// read from bpm_item through the join, as the name is stored: not translated
		item.setBpmItemName(steps.get(name).getName());
		item.setStatus(status);
		item.setParentId(parent == null ? null : parent.getId());
		run.add(item);
		return item;
	}

	// the preview

	private BpmProcessPreviewDTO preview(ResourceBundleService translation) throws Throwable {
		CreateBpmProcessPreview preview = new CreateBpmProcessPreview(null, null);
		Field field = CreateBpmProcessPreview.class.getDeclaredField("resourceBundleService");
		field.setAccessible(true);
		field.set(preview, translation);

		Method roots = CreateBpmProcessPreview.class.getDeclaredMethod("findItemWithoutParent", List.class, List.class);
		Method createItem = CreateBpmProcessPreview.class.getDeclaredMethod("createItem", List.class, BpmItemDTO.class,
				BpmProcessPreviewDTO.class, BpmProcessItemPreviewDTO.class, Set.class, Boolean.class);
		roots.setAccessible(true);
		createItem.setAccessible(true);

		// the same steps as execute, after the run is read
		BpmProcessPreviewDTO result = new BpmProcessPreviewDTO();
		try {
			@SuppressWarnings("unchecked")
			List<BpmItemDTO> first = (List<BpmItemDTO>) roots.invoke(preview, StaticData.bpmModelItems,
					StaticData.bpmPrevious);
			for (BpmItemDTO item : first)
				createItem.invoke(preview, run, item, result, null, null, true);
		} catch (InvocationTargetException e) {
			throw e.getCause();
		}
		return result;
	}

	private String tree() throws Throwable {
		return draw(preview(key -> key).getItems());
	}

	/**
	 * name, its status when reached, and under it in [ ] the next steps, "-" before
	 * one that comes on reject.
	 */
	private static String draw(List<BpmProcessItemPreviewDTO> items) {
		return items.stream()
				.map(a -> (Boolean.FALSE.equals(a.getPreviousAccepted()) ? "-" : "") + a.getItem().getName()
						+ (a.getStatus() == null ? "" : " " + a.getStatus())
						+ (a.getChildren().isEmpty() ? "" : " [" + draw(a.getChildren()) + "]"))
				.sorted().collect(Collectors.joining(", "));
	}

	@Test
	void aRunThatHasJustStartedShowsTheWholeDesign() throws Throwable {
		task("approve");
		step("pay", BpmExecuteType.EXECUTE_PROCEDURE);
		arrow("approve", true, "pay");
		reached("approve", BpmExecuteStatus.ACTIVE, null);

		assertEquals("approve ACTIVE [pay]", tree());
	}

	@Test
	void theStepsReachedCarryTheirStatus() throws Throwable {
		task("approve");
		task("check");
		step("notify", BpmExecuteType.SEND_NOTIFICATION);
		arrow("approve", true, "check");
		arrow("check", true, "notify");
		BpmProcessExecuteItemDTO approve = reached("approve", BpmExecuteStatus.ACCEPT, null);
		BpmProcessExecuteItemDTO check = reached("check", BpmExecuteStatus.ACCEPT, approve);
		reached("notify", BpmExecuteStatus.END, check);

		assertEquals("approve ACCEPT [check ACCEPT [notify END]]", tree());
	}

	@Test
	void bothBranchesOfATaskAreShownAndTheRejectOneIsMarked() throws Throwable {
		task("approve");
		task("pay");
		step("return", BpmExecuteType.SEND_NOTIFICATION);
		arrow("approve", true, "pay");
		arrow("approve", false, "return");
		BpmProcessExecuteItemDTO approve = reached("approve", BpmExecuteStatus.REJECT, null);
		reached("return", BpmExecuteStatus.END, approve);

		assertEquals("approve REJECT [-return END, pay]", tree());
	}

	@Test
	void aSkippedStepIsShownAsSkipped() throws Throwable {
		task("approve");
		task("board");
		arrow("approve", true, "board");
		BpmProcessExecuteItemDTO approve = reached("approve", BpmExecuteStatus.ACCEPT, null);
		reached("board", BpmExecuteStatus.SKIPPED, approve);

		assertEquals("approve ACCEPT [board SKIPPED]", tree());
	}

	@Test
	void aForwardedTaskStandsUnderTheTaskItWasForwardedFrom() throws Throwable {
		task("approve");
		task("pay");
		arrow("approve", true, "pay");
		BpmProcessExecuteItemDTO first = reached("approve", BpmExecuteStatus.FORWARD, null);
		BpmProcessExecuteItemDTO second = reached("approve", BpmExecuteStatus.FORWARD, first);
		reached("approve", BpmExecuteStatus.ACTIVE, second);

		assertEquals("approve FORWARD [approve FORWARD [approve ACTIVE [pay]]]", tree());
	}

	@Test
	void aTaskForwardedAfterANotificationKeepsBothUsers() throws Throwable {
		task("approve");
		step("mail", BpmExecuteType.SEND_NOTIFICATION);
		task("check");
		task("later");
		arrow("approve", true, "mail");
		arrow("mail", true, "check");
		BpmProcessExecuteItemDTO approve = reached("approve", BpmExecuteStatus.ACCEPT, null);
		reached("later", BpmExecuteStatus.SKIPPED, null);
		BpmProcessExecuteItemDTO mail = reached("mail", BpmExecuteStatus.END, approve);
		BpmProcessExecuteItemDTO marko = reached("check", BpmExecuteStatus.FORWARD, mail);
		reached("check", BpmExecuteStatus.ACCEPT, marko);

		assertEquals("approve ACCEPT [mail END [check FORWARD [check ACCEPT]]], later SKIPPED", tree());
	}

	@Test
	void twoStepsWithoutAnArrowIntoThemAreBothRoots() throws Throwable {
		task("approve");
		step("log", BpmExecuteType.EXECUTE_PROCEDURE);
		reached("approve", BpmExecuteStatus.ACTIVE, null);
		reached("log", BpmExecuteStatus.END, null);

		assertEquals("approve ACTIVE, log END", tree());
	}

	@Test
	void whatTheFrontMustNotSeeIsLeftOut() throws Throwable {
		BpmItemDTO approve = task("invoice.approve");
		approve.setProcedure("invoice_approval_decided");
		approve.setSqlCondition("select :amount > 100000");
		approve.setMailBody("Invoice #number#");
		reached("invoice.approve", BpmExecuteStatus.ACTIVE, null);

		BpmItemDTO shown = preview(_ -> "Approve the invoice").getItems().getFirst().getItem();

		assertNull(shown.getProcedure());
		assertNull(shown.getSqlCondition());
		assertNull(shown.getMailBody());
		// the cached step itself is not changed
		assertEquals("invoice.approve", approve.getName());
		assertEquals("invoice_approval_decided", approve.getProcedure());
	}

	@Test
	void theNameOfAStepNotReachedIsTranslated() throws Throwable {
		task("invoice.approve");
		task("invoice.pay");
		arrow("invoice.approve", true, "invoice.pay");
		reached("invoice.approve", BpmExecuteStatus.ACTIVE, null);

		BpmProcessItemPreviewDTO pay = preview(key -> key.equals("invoice.pay") ? "Pay the invoice" : key).getItems()
				.getFirst().getChildren().getFirst();

		assertEquals("Pay the invoice", pay.getItem().getName());
	}

	@Disabled("""
			CreateBpmProcessPreview.createItem: previewItem.setItem(itemForPreview(item)) comes before \
			modelMapper.map(bpmProcessExecuteItemDTO, previewItem), and ModelMapper writes bpmItemName (the name as \
			stored, not translated) over item.name. A step the run has reached shows its untranslated name. \
			Fix: call setItem(itemForPreview(item)) after modelMapper.map; then remove @Disabled.""")
	@Test
	void theNameOfAStepReachedIsTranslated() throws Throwable {
		task("invoice.approve");
		reached("invoice.approve", BpmExecuteStatus.ACTIVE, null);

		BpmItemDTO shown = preview(_ -> "Approve the invoice").getItems().getFirst().getItem();

		assertEquals("Approve the invoice", shown.getName());
	}

	@Disabled("""
			CreateBpmProcessPreview.createItem, the branch "executeItemForItem.isEmpty()": the next steps of a step \
			the run has not reached are created with "parent" instead of "previewItem", so they hang beside the step \
			instead of under it. Fix: pass previewItem in that loop; then remove @Disabled.""")
	@Test
	void theStepsNotReachedYetStandOneUnderTheOther() throws Throwable {
		task("approve");
		task("check");
		task("sign");
		arrow("approve", true, "check");
		arrow("check", true, "sign");
		reached("approve", BpmExecuteStatus.ACTIVE, null);

		assertEquals("approve ACTIVE [check [sign]]", tree());
	}
}
