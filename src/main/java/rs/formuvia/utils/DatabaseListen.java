package rs.formuvia.utils;

import rs.formuvia.administration.entity.AppUser;
import rs.formuvia.administration.entity.AppUserRole;
import rs.formuvia.administration.entity.RabbitServer;
import rs.formuvia.administration.entity.Role;
import rs.formuvia.administration.entity.Smtp;
import rs.formuvia.bpm.entity.BpmGroup;
import rs.formuvia.bpm.entity.BpmGroupUser;
import rs.formuvia.bpm.entity.BpmItem;
import rs.formuvia.bpm.entity.BpmItemChangeColumn;
import rs.formuvia.bpm.entity.BpmItemMailReceive;
import rs.formuvia.bpm.entity.BpmItemPrevious;
import rs.formuvia.bpm.entity.BpmModel;
import rs.formuvia.common.entity.SystemConfiguration;
import rs.formuvia.common.entity.Translation;
import rs.formuvia.model.entity.Model;
import rs.formuvia.model.entity.ModelColumn;
import rs.formuvia.model.entity.ModelColumnCondition;
import rs.formuvia.model.entity.ModelFile;
import rs.formuvia.model.entity.ModelJasper;
import rs.formuvia.model.entity.ModelProcedure;
import rs.formuvia.model.entity.ModelRabbit;
import rs.formuvia.model.entity.ModelTrigger;
import rs.formuvia.quartz.entity.JobItem;
import rs.formuvia.quartz.entity.Webhook;
import rs.formuvia.report.entity.Report;
import rs.formuvia.report.entity.ReportGroup;
import rs.formuvia.report.entity.ReportParameter;

public enum DatabaseListen {

	listen_appuser(AppUser.class), listen_appuser_role(AppUserRole.class), listen_role(Role.class),
	listen_model(Model.class), listen_model_column(ModelColumn.class), listen_model_file(ModelFile.class),
	listen_model_column_condition(ModelColumnCondition.class), listen_model_procedure(ModelProcedure.class),
	listen_model_trigger(ModelTrigger.class), listen_model_jasper(ModelJasper.class),
	listen_report_group(ReportGroup.class), listen_report(Report.class), listen_report_parameter(ReportParameter.class),
	listen_job_item(JobItem.class), listen_smtp(Smtp.class), listen_webhook(Webhook.class),
	listen_bpm_group(BpmGroup.class), listen_bpm_model(BpmModel.class), listen_bpm_item(BpmItem.class),
	listen_bpm_item_previous(BpmItemPrevious.class), listen_bpm_item_mail_receive(BpmItemMailReceive.class),
	listen_bpm_item_change_column(BpmItemChangeColumn.class), listen_bpm_group_user(BpmGroupUser.class),
	listen_rabbit_server(RabbitServer.class), listen_model_rabbit(ModelRabbit.class),
	listen_translation(Translation.class), listen_system_configuration(SystemConfiguration.class);

	public Class<?> entityClass;

	private DatabaseListen(Class<?> entityClass) {
		this.entityClass = entityClass;
	}

}
