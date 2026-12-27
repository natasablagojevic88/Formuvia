package rs.formuvia.utils;

public class ApiRoute {

	public static final String login = "/login";
	public static final String loginLogout = "/login/logout";
	public static final String loginCode = "/login/code";

	public static final String session = "/session";
	public static final String sessionChangePassword = "/session/change-password";

	public static final String home = "/home";

	public static final String appuser = "/appuser";
	public static final String appuserId = "/appuser/{id}";
	public static final String appuserTable = "/appuser/table";
	public static final String appuserAllRoles = "/appuser/all-roles";

	public static final String role = "/role";
	public static final String roleId = "/role/{id}";
	public static final String roleTable = "/role/table";

	public static final String exportTable = "/export-table";

	public static final String history = "/history/{className}/{id}";

	public static final String model = "/model";
	public static final String modelTree = "/model/tree";
	public static final String modelId = "/model/{id}";
	public static final String modelListOfValues = "/model/list-of-values/{id}";
	public static final String modelUpdateProcedure = "/model/procedure";
	public static final String modelUpdateProcedureId = "/model/procedure/{id}";
	public static final String modelUpdateTrigger = "/model/trigger";
	public static final String modelUpdateTriggerId = "/model/trigger/{id}";
	public static final String modelUpdateJasper = "/model/jasper";
	public static final String modelUpdateJasperId = "/model/jasper/{id}";

	public static final String modelColumn = "/model-column";
	public static final String modelColumnId = "/model-column/{id}";
	public static final String modelColumnTable = "/model-column/list/{modelId}";
	public static final String modelColumnCondition = "/model-column/condition";
	public static final String modelColumnConditionId = "/model-column/condition/{id}";

	public static final String modelPreviewTable = "/preview/model/{modelId}";
	public static final String modelPreviewTableWithParent = "/preview/model/{modelId}/{parentId}";
	public static final String modelPreviewForm = "/preview/form/{modelId}";
	public static final String modelPreviewFormWithId = "/preview/form/{modelId}/{id}";
	public static final String modelPreviewFormFromTable = "/preview/table/form/{currentModelId}/{modelId}/{id}";
	public static final String modelPreviewFormWithParent = "/preview/form/{modelId}/parent/{parent}";
	public static final String modelPreviewUpdate = "/preview/update/{modelId}";
	public static final String modelPreviewDelete = "/preview/delete/{modelId}/{id}";
	public static final String modelPreviewHistory = "/preview/history/{modelId}/{id}";
	public static final String modelPreviewRow = "/preview/row/{modelId}/{id}";
	public static final String modelDownloadFile = "/preview/download/{modelId}/{id}/{columnName}";
	public static final String modelPreviewDownloadTemplate = "/preview/template/download/{modelId}";
	public static final String modelPreviewUploadTemplate = "/preview/template/upload/{modelId}/{fileTemplateId}";
	public static final String modelPreviewUploadTemplateWithParent = "/preview/template/upload/{modelId}/{fileTemplateId}/{parentId}";
	public static final String modelListFileVersion = "/preview/download/{modelId}/{id}/{columnName}/version";
	public static final String modelDownloadFileVersion = "/preview/download/{modelId}/{id}/{columnName}/version/{versionId}";
	public static final String modelPreviewTableTotal = "/preview/model/{modelId}/total";
	public static final String modelPreviewTableWithParentTotal = "/preview/model/{modelId}/{parentId}/total";
	public static final String modelChangeColumn = "/preview/change/{modelId}/{columnName}";
	public static final String modelExecuteProcedure = "/preview/execute-procedure/{procedureId}/{id}";
	public static final String modelJasperPrint = "/preview/jasper/{modelJasperId}/{id}";
	public static final String modelJobTable = "/model/job/table/{modelId}";
	public static final String modelJob = "/model/job";
	public static final String modelProcessList = "/model/process/list/{modelId}/{id}";
	public static final String modelProcessPreview = "/model/process/list/{processId}";
	public static final String modelProcessRabbitmqList = "/model/rabbitmq/list/{modelId}";
	public static final String modelProcessRabbitmq = "/model/rabbitmq";
	public static final String modelProcessRabbitmqId = "/model/rabbitmq/{id}";

	public static final String fileUpload = "/file-upload";

	public static final String listAllFunctions = "/function/{functionType}";
	public static final String listAllFunctionsWithDataType = "/function/{functionType}/{dataType}";

	public static final String reportGroup = "/report-group";
	public static final String reportGroupTable = "/report-group/table";
	public static final String reportGroupId = "/report-group/{id}";

	public static final String report = "/report";
	public static final String reportTable = "/report/table/{reportGroupId}";
	public static final String reportId = "/report/{id}";
	public static final String reportParameter = "/report/parameter";
	public static final String reportParameterId = "/report/parameter/{id}";
	public static final String reportParameterTable = "/report/parameter/table/{reportId}";
	public static final String reportParameterOrderNumber = "/report/parameter/next-order-number/{reportId}";
	public static final String reportJobTable = "/report/job/table/{reportId}";
	public static final String reportJob = "/report/job";
	public static final String reportJobId = "/report/job/{id}";

	public static final String webhookListJobs = "/webhook/list/jobs/{jobId}";
	public static final String webhookListProcesses = "/webhook/list/processes/{processId}";
	public static final String webhookJob = "/webhook/job";
	public static final String webhookProcess = "/webhook/process";
	public static final String webhookId = "/webhook/{id}";

	public static final String webhookExecute = "/execute/webhook/{id}";
	public static final String webhookExecuteProcesses = "/execute/webhook/processes/{id}/{dataId}";

	public static final String reportPreview = "/report/preview/{reportId}";
	public static final String reportPreviewTable = "/report/preview/{reportId}/table";
	public static final String reportPreviewExcel = "/report/preview/{reportId}/excel";
	public static final String reportPreviewExecute = "/report/preview/{reportId}/execute";
	public static final String reportPreviewJasper = "/report/preview/{reportId}/jasper";
	public static final String reportPreviewJson = "/report/preview/{reportId}/json";

	public static final String openApiModule = "/openapi-module.json";

	public static final String smtp = "/smtp";
	public static final String smtpId = "/smtp/{id}";
	public static final String smtpTable = "/smtp/table";
	public static final String smtpTestMail = "/smtp/test-mail/{smtpId}";

	public static final String jobList = "/job/list";
	public static final String jobId = "/job/{id}";
	public static final String jobExecuteId = "/job/execute/{id}";
	public static final String jobLogsId = "/job/logs/{id}";

	public static final String notificationCount = "/notification/count";
	public static final String notificationListUnseen = "/notification/list/unseen";
	public static final String notificationListAll = "/notification/list/all";
	public static final String notificationSeen = "/notification/seen/{id}";
	public static final String notificationUnSeen = "/notification/unseen/{id}";

	public static final String websocketNotification = "/websocket/notification/{id}";

	public static final String bpmModelList = "/bpm-model/{modelId}/table";
	public static final String bpmModel = "/bpm-model";
	public static final String bpmModelId = "/bpm-model/{id}";
	public static final String bpmModelAllGroups = "/bpm-model/all-groups";

	public static final String bpmGroupTable = "/bpm-group/table";
	public static final String bpmGroup = "/bpm-group";
	public static final String bpmGroupId = "/bpm-group/{id}";
	public static final String bpmGroupAllUser = "/bpm-group/all-users";

	public static final String bpmProcessExecute = "/bpm-process-execute/{processModelId}/{dataId}";
	public static final String bpmProcessTakeTask = "/bpm-process-execute/take-task/{taskId}";
	public static final String bpmProcessReturnTask = "/bpm-process-execute/return-task/{taskId}";
	public static final String bpmProcessShowTask = "/bpm-process-execute/show-task/{taskId}";
	public static final String bpmProcessListTask = "/bpm-process-execute/list-task";
	public static final String bpmProcessAnswerTask = "/bpm-process-execute/answer/{taskId}";
	public static final String bpmProcessAllUsers = "/bpm-process-execute/all-users";
	public static final String bpmProcessDownloadFile = "/bpm-process-execute/download-file/{taskId}/{columnName}";

	public static final String restApiListReports = "/rest-api/list/reports/{reportId}";
	public static final String restApiListModel = "/rest-api/list/models/{modelId}";
	public static final String restApiReport = "/rest-api/report";
	public static final String restApiModel = "/rest-api/model";
	public static final String restApiListId = "/rest-api/{id}";

	public static final String executeRestApi = "/execute/rest-api/{id}";
	public static final String executeRestApiWithId = "/execute/rest-api/{id}/{dataId}";

	public static final String rabbitmqServerTable = "/rabbitmq-server/table";
	public static final String rabbitmqServer = "/rabbitmq-server";
	public static final String rabbitmqServerId = "/rabbitmq-server/{id}";
	public static final String rabbitmqServerCheckConnection = "/rabbitmq-server/check-connection/{id}";

	public static final String translationTable = "/translation/table";
	public static final String translation = "/translation";
	public static final String translationId = "/translation/{id}";

	public static final String exportSchema = "/export-schema";
	public static final String exportSchemaRoutines = "/export-schema/routines";
	public static final String importSchema = "/import-schema/{fileTemplateId}";

	public static final String systemConfiguration = "/system-configuration";
}
