package rs.formuvia.utils;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;

import org.quartz.Scheduler;

import com.rabbitmq.client.Channel;

import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.websocket.Session;
import rs.formuvia.administration.dto.AppUserRoleDTO;
import rs.formuvia.administration.dto.RabbitServerDTO;
import rs.formuvia.administration.dto.RoleDTO;
import rs.formuvia.administration.dto.SmtpDTO;
import rs.formuvia.administration.entity.AppUser;
import rs.formuvia.bpm.dto.BpmGroupDTO;
import rs.formuvia.bpm.dto.BpmGroupUserDTO;
import rs.formuvia.bpm.dto.BpmItemChangeColumnDTO;
import rs.formuvia.bpm.dto.BpmItemDTO;
import rs.formuvia.bpm.dto.BpmItemMailReceiveDTO;
import rs.formuvia.bpm.dto.BpmItemPreviousDTO;
import rs.formuvia.bpm.dto.BpmModelDTO;
import rs.formuvia.common.dto.ComboboxDTO;
import rs.formuvia.common.dto.SystemConfigurationDTO;
import rs.formuvia.common.dto.TranslationDTO;
import rs.formuvia.model.dto.ModelColumnConditionDTO;
import rs.formuvia.model.dto.ModelColumnDTO;
import rs.formuvia.model.dto.ModelDTO;
import rs.formuvia.model.dto.ModelFileDTO;
import rs.formuvia.model.dto.ModelJasperDTO;
import rs.formuvia.model.dto.ModelProcedureDTO;
import rs.formuvia.model.dto.ModelRabbitDTO;
import rs.formuvia.model.dto.ModelTriggerDTO;
import rs.formuvia.quartz.dto.JobItemDTO;
import rs.formuvia.quartz.dto.WebhookDTO;
import rs.formuvia.report.dto.ReportDTO;
import rs.formuvia.report.dto.ReportGroupDTO;
import rs.formuvia.report.dto.ReportParameterDTO;

public class StaticData {

	public static volatile boolean shutingDown = false;

	public static List<Class<?>> allClasses = new ArrayList<>();
	public static Map<Class<?>, List<Field>> classFields = new ConcurrentHashMap<>();
	public static Map<String, Class<?>> allClassesByName = new ConcurrentHashMap<>();
	public static final Jsonb JSONB = JsonbBuilder.create();

	public static Properties appProperties = new Properties();
	public static BlockingQueue<Connection> connections = new LinkedBlockingQueue<>();
	public static Set<Connection> allConnections = ConcurrentHashMap.newKeySet();

	public static Scheduler localScheduler;
	public static Scheduler databaseScheduler;
	public static Connection databaseListenConnection;
	public static Connection postgresAppenderConnection;
	public static List<MenuInfo> menuInfos = new ArrayList<>();
	public static Map<UUID, com.rabbitmq.client.Connection> rabbitConnections = new ConcurrentHashMap<>();
	public static Map<UUID, Channel> rabbitChannels = new ConcurrentHashMap<>();
	public static volatile Map<String, TranslationDTO> mapTranslation = new ConcurrentHashMap<>();

	public static volatile List<AppUser> appUsers = new ArrayList<>();
	public static volatile List<AppUserRoleDTO> appUserRoles = new ArrayList<>();
	public static volatile List<RoleDTO> roles = new ArrayList<>();
	public static volatile List<ModelDTO> models = new ArrayList<>();
	public static volatile List<ModelColumnDTO> modelColumns = new ArrayList<>();
	public static volatile List<ModelColumnConditionDTO> modelColumnsConditions = new ArrayList<>();
	public static volatile List<ModelFileDTO> modelFiles = new ArrayList<>();
	public static volatile List<ModelProcedureDTO> modelProcedures = new ArrayList<>();
	public static volatile List<ModelTriggerDTO> modelTriggers = new ArrayList<>();
	public static volatile List<ModelJasperDTO> modelJaspers = new ArrayList<>();
	public static volatile List<ReportGroupDTO> reportGroups = new ArrayList<>();
	public static volatile List<ReportDTO> reports = new ArrayList<>();
	public static volatile List<ReportParameterDTO> reportParameters = new ArrayList<>();
	public static volatile List<SmtpDTO> smtps = new ArrayList<>();
	public static volatile List<JobItemDTO> jobItems = new ArrayList<>();
	public static volatile List<WebhookDTO> webhooks = new ArrayList<>();
	public static volatile List<BpmGroupDTO> bpmGroups = new ArrayList<>();
	public static volatile List<BpmModelDTO> bpmModels = new ArrayList<>();
	public static volatile List<BpmItemDTO> bpmModelItems = new ArrayList<>();
	public static volatile List<BpmItemPreviousDTO> bpmPrevious = new ArrayList<>();
	public static volatile List<BpmItemMailReceiveDTO> bpmItemMaisReceives = new ArrayList<>();
	public static volatile List<BpmItemChangeColumnDTO> bpmItemsChangeColumns = new ArrayList<>();
	public static volatile List<BpmGroupUserDTO> bpmGroupUsers = new ArrayList<>();
	public static volatile List<RabbitServerDTO> rabbitmqs = new ArrayList<>();
	public static volatile List<ModelRabbitDTO> rabbitmqModels = new ArrayList<>();
	public static volatile List<TranslationDTO> translation = new ArrayList<>();
	public static volatile List<SystemConfigurationDTO> systemConfigurations = new ArrayList<>();

	public static volatile Map<UUID, List<ComboboxDTO>> modelCodebook = new ConcurrentHashMap<>();
	public static volatile Set<UUID> modelsToListen = ConcurrentHashMap.newKeySet();

	public static Map<UUID, Set<Session>> websocketSession = new ConcurrentHashMap<>();

}
