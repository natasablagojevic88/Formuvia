package rs.formuvia.model.utils;

import java.sql.Connection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.modelmapper.ModelMapper;

import jakarta.servlet.http.HttpServletRequest;
import rs.formuvia.bpm.dto.BpmItemDTO;
import rs.formuvia.bpm.dto.BpmItemPreviousDTO;
import rs.formuvia.bpm.dto.BpmProcessExecuteItemDTO;
import rs.formuvia.bpm.entity.BpmModel;
import rs.formuvia.bpm.entity.BpmProcessExecute;
import rs.formuvia.bpm.utils.ExecuteProcess;
import rs.formuvia.common.service.CommonService;
import rs.formuvia.common.service.ResourceBundleService;
import rs.formuvia.common.service.impl.CommonServiceImpl;
import rs.formuvia.common.service.impl.ResourceBundleServiceImpl;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.service.impl.DatabaseServiceImpl;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.ExecuteQuery;
import rs.formuvia.model.dto.BpmProcessItemPreviewDTO;
import rs.formuvia.model.dto.BpmProcessPreviewDTO;
import rs.formuvia.utils.StaticData;

public class CreateBpmProcessPreview implements ExecuteQuery<BpmProcessPreviewDTO> {
	private final HttpServletRequest httpServletRequest;
	private final UUID processId;

	private DatabaseService databaseService = new DatabaseServiceImpl();
	private CommonService commonService;
	private ModelMapper modelMapper = new ModelMapper();
	private ResourceBundleService resourceBundleService;

	public CreateBpmProcessPreview(HttpServletRequest httpServletRequest, UUID processId) {
		this.httpServletRequest = httpServletRequest;
		this.processId = processId;
		this.commonService = new CommonServiceImpl(this.httpServletRequest);
		this.resourceBundleService = new ResourceBundleServiceImpl(this.httpServletRequest);
	}

	@Override
	public BpmProcessPreviewDTO execute(Connection connection) throws Exception {
		BpmProcessPreviewDTO bpmProcessPreviewDTO = new BpmProcessPreviewDTO();
		BpmProcessExecute bpmProcessExecute = this.databaseService.findById(processId, BpmProcessExecute.class,
				connection);
		commonService.checkRole(bpmProcessExecute.getModel().getModel().getPreviewRole().getCode());
		List<BpmProcessExecuteItemDTO> executeItems = this.databaseService.findAll(
				DatabaseParameter.valueOf(new DatabaseFilter[] {
						DatabaseFilter.valueOf("processExecuteId", bpmProcessExecute.getId().toString()) }),
				BpmProcessExecuteItemDTO.class, connection);

		modelMapper.map(bpmProcessExecute, bpmProcessPreviewDTO);
		bpmProcessPreviewDTO.setModelName(this.resourceBundleService.getText(bpmProcessPreviewDTO.getModelName()));

		BpmModel bpmModel = bpmProcessExecute.getModel();
		List<BpmItemDTO> listItems = StaticData.bpmModelItems.stream()
				.filter(a -> a.getBpmModelId().equals(bpmModel.getId())).collect(Collectors.toList());

		List<BpmItemPreviousDTO> itemPrevious = StaticData.bpmPrevious.stream()
				.filter(a -> a.getItemBpmModelId().equals(bpmModel.getId())).collect(Collectors.toList());

		for (BpmItemDTO item : findItemWithoutParent(listItems, itemPrevious))
			createItem(executeItems, item, bpmProcessPreviewDTO, null, null, true);

		return bpmProcessPreviewDTO;
	}

	private BpmItemDTO itemForPreview(BpmItemDTO item) {
		BpmItemDTO copy = new BpmItemDTO();
		copy.setId(item.getId());
		copy.setName(this.resourceBundleService.getText(item.getName()));
		copy.setBpmGroupName(
				item.getBpmGroupName() == null ? null : this.resourceBundleService.getText(item.getBpmGroupName()));
		copy.setAppUserName(item.getAppUserName());
		copy.setAppUserSurname(item.getAppUserSurname());
		copy.setType(item.getType());
		copy.setIsAcceptEnd(item.getIsAcceptEnd());
		copy.setIsRejectEnd(item.getIsRejectEnd());
		return copy;
	}

	private void createItem(List<BpmProcessExecuteItemDTO> executeItems, BpmItemDTO item,
			BpmProcessPreviewDTO bpmProcessPreviewDTO, BpmProcessItemPreviewDTO parent, Set<UUID> usedIds,
			Boolean previousAccepted) {
		List<BpmProcessExecuteItemDTO> executeItemForItem = executeItems.stream()
				.filter(a -> a.getBpmItemId().equals(item.getId())).collect(Collectors.toList());

		List<UUID> ids = executeItemForItem.stream().map(a -> a.getId()).collect(Collectors.toList());
		Boolean firstEntered = usedIds == null;
		usedIds = usedIds == null ? new HashSet<>() : usedIds;
		for (BpmProcessExecuteItemDTO bpmProcessExecuteItemDTO : executeItemForItem) {
			BpmProcessItemPreviewDTO previewItem = new BpmProcessItemPreviewDTO();

			if (parent != null)
				previewItem.setPreviousAccepted(previousAccepted);

			if (usedIds.contains(bpmProcessExecuteItemDTO.getId()))
				continue;

			if (firstEntered && bpmProcessExecuteItemDTO.getParentId() != null)
				if (ids.contains(bpmProcessExecuteItemDTO.getParentId()))
					continue;

			this.modelMapper.map(bpmProcessExecuteItemDTO, previewItem);
			previewItem.setItem(itemForPreview(item));

			usedIds.add(bpmProcessExecuteItemDTO.getId());

			List<BpmProcessExecuteItemDTO> children = executeItemForItem.stream().filter(a -> a.getParentId() != null)
					.filter(a -> a.getParentId().equals(bpmProcessExecuteItemDTO.getId())).toList();

			if (!children.isEmpty()) {
				createItem(executeItems, item, bpmProcessPreviewDTO, previewItem, usedIds, true);
			} else {

				for (BpmItemPreviousDTO link : ExecuteProcess.findChilden(bpmProcessExecuteItemDTO.getBpmItemId()))
					for (BpmItemDTO chid : ExecuteProcess.findItemsFromIds(List.of(link.getItemId()),
							item.getBpmModelId()))
						createItem(executeItems, chid, bpmProcessPreviewDTO, previewItem, null,
								link.getPreviousAccept());
			}

			if (parent == null)
				bpmProcessPreviewDTO.getItems().add(previewItem);
			else
				parent.getChildren().add(previewItem);
		}

		if (executeItemForItem.isEmpty()) {
			BpmProcessItemPreviewDTO previewItem = new BpmProcessItemPreviewDTO();
			previewItem.setItem(itemForPreview(item));
			if (parent != null)
				previewItem.setPreviousAccepted(previousAccepted);

			for (BpmItemPreviousDTO link : ExecuteProcess.findChilden(item.getId()))
				for (BpmItemDTO chid : ExecuteProcess.findItemsFromIds(List.of(link.getItemId()), item.getBpmModelId()))
					createItem(executeItems, chid, bpmProcessPreviewDTO, previewItem, null, link.getPreviousAccept());

			if (parent == null)
				bpmProcessPreviewDTO.getItems().add(previewItem);
			else
				parent.getChildren().add(previewItem);
		}

	}

	private List<BpmItemDTO> findItemWithoutParent(List<BpmItemDTO> listItems, List<BpmItemPreviousDTO> itemPrevious) {
		List<UUID> itemsIds = itemPrevious.stream().map(a -> a.getItemId()).collect(Collectors.toList());

		return listItems.stream().filter(a -> !itemsIds.contains(a.getId())).collect(Collectors.toList());
	}

}
