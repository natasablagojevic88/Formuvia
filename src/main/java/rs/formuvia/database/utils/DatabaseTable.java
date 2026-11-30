package rs.formuvia.database.utils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.formuvia.common.dto.ComboboxDTO;
import rs.formuvia.model.dto.ModelPreviewJasperDTO;
import rs.formuvia.model.dto.ModelPreviewProcedureDTO;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class DatabaseTable<C> {

	private String name;

	private String description;

	private String className;

	private String saveUrl;

	private Boolean hasAdd = true;

	private Boolean hasUpdate = true;

	private Boolean hasDelete = true;

	private List<DatabaseColumn> column = new ArrayList<>();

	private List<C> list = new ArrayList<>();

	private Long total;

	private Integer numberOfPages;

	private LinkedHashMap<String, BigDecimal> totalColumns = new LinkedHashMap<>();

	private List<DatabaseColumn> allColumns = new ArrayList<>();

	private List<DatabaseSubTable> subTables = new ArrayList<>();

	private Map<UUID, List<ComboboxDTO>> parentCodebook = new ConcurrentHashMap<>();

	private List<ModelPreviewProcedureDTO> procedures = new ArrayList<>();

	private List<ModelPreviewJasperDTO> jaspers = new ArrayList<>();

	private List<ComboboxDTO> processes = new ArrayList<>();

}
