package rs.formuvia.common.service.impl;

import java.net.HttpURLConnection;
import java.util.List;
import java.util.UUID;

import org.jvnet.hk2.annotations.Service;
import org.modelmapper.ModelMapper;
import org.modelmapper.PropertyMap;

import jakarta.inject.Inject;
import rs.formuvia.common.dto.RestApiDTO;
import rs.formuvia.common.entity.RestApi;
import rs.formuvia.common.service.RestApiService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.NotNullException;
import rs.formuvia.exceptions.UniqueException;
import rs.formuvia.model.dto.ModelDTO;
import rs.formuvia.model.enums.ModelType;
import rs.formuvia.model.service.impl.ModelPreviewServiceImpl;
import rs.formuvia.report.entity.Report;
import rs.formuvia.report.enums.ReportType;
import rs.formuvia.utils.StringUtils;

@Service
public class RestApiServiceImpl implements RestApiService {

	@Inject
	private DatabaseService databaseService;

	private ModelMapper modelMapper = new ModelMapper();

	@Override
	public List<RestApiDTO> getList(UUID reportId, UUID modelId) {
		DatabaseParameter databaseParameter = new DatabaseParameter();

		if (StringUtils.notNull(reportId))
			databaseParameter.getFilters().add(DatabaseFilter.valueOf("reportId", reportId.toString()));

		if (StringUtils.notNull(modelId))
			databaseParameter.getFilters().add(DatabaseFilter.valueOf("modelId", modelId.toString()));

		return this.databaseService.findAll(databaseParameter, RestApiDTO.class);
	}

	@Override
	public RestApiDTO getUpdate(RestApiDTO restApiDTO, Boolean isReport, Boolean isModel) {

		RestApi restApi = StringUtils.isNull(restApiDTO.getId()) ? new RestApi()
				: this.databaseService.findById(restApiDTO.getId(), RestApi.class);

		if (isReport && StringUtils.isNull(restApiDTO.getReportId()))
			throw new NotNullException(UniqueException.findFieldFromList(RestApiDTO.class, "reportId"));

		if (isReport) {
			if (!this.databaseService.findById(restApiDTO.getReportId(), Report.class).getType()
					.equals(ReportType.JSON))
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "wrongReportType", null);
			restApiDTO.setModelId(null);
			restApiDTO.setCanInsert(false);
			restApiDTO.setCanUpdate(false);
			restApiDTO.setCanDelete(false);

		}

		if (isModel && StringUtils.isNull(restApiDTO.getModelId()))
			throw new NotNullException(UniqueException.findFieldFromList(RestApiDTO.class, "modelId"));

		if (isModel) {
			ModelDTO modelDTO = ModelPreviewServiceImpl.findModel(restApiDTO.getModelId());
			if (!modelDTO.getType().equals(ModelType.TABLE))
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "restApiOnlyTable", modelDTO.getType());
			restApiDTO.setReportId(null);
		}

		if (StringUtils.isNull(restApiDTO.getId())) {
			restApi.setBearerToken(WebhookServiceImpl.getRandomToken());

			if (restApiDTO.getUseCertificate()) {
				if (StringUtils.isNull(restApiDTO.getCertificate()))
					throw new NotNullException(UniqueException.findFieldFromList(RestApiDTO.class, "certificate"));

				restApiDTO.setCertificate(WebhookServiceImpl.readCertificate(restApiDTO.getCertificate()));
			} else {
				restApiDTO.setCertificate(null);
			}
		} else {
			if (restApiDTO.getUseCertificate()) {
				if (StringUtils.isNull(restApiDTO.getCertificate()) && StringUtils.isNull(restApi.getCertificate()))
					throw new NotNullException(UniqueException.findFieldFromList(RestApiDTO.class, "certificate"));

				if (StringUtils.notNull(restApiDTO.getCertificate()))
					restApiDTO.setCertificate(WebhookServiceImpl.readCertificate(restApiDTO.getCertificate()));
				else
					restApiDTO.setCertificate(restApi.getCertificate());

			} else {
				restApiDTO.setCertificate(null);
			}
		}

		customModelMapper().map(restApiDTO, restApi);

		restApi = this.databaseService.save(restApi);
		return this.modelMapper.map(restApi, RestApiDTO.class);
	}

	private ModelMapper customModelMapper() {
		ModelMapper modelMapper = new ModelMapper();
		modelMapper.addMappings(new PropertyMap<RestApiDTO, RestApi>() {

			@Override
			protected void configure() {
				skip(destination.getBearerToken());

			}
		});
		return modelMapper;
	}

	@Override
	public void getDelete(UUID id) {
		RestApi restApi = this.databaseService.findById(id, RestApi.class);
		this.databaseService.delete(restApi);

	}

}
