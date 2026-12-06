package rs.formuvia.common.service.impl;

import java.io.ByteArrayInputStream;
import java.net.HttpURLConnection;
import java.security.SecureRandom;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateFactory;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.UUID;

import org.jvnet.hk2.annotations.Service;
import org.modelmapper.ModelMapper;

import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import rs.formuvia.common.service.WebhookService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.database.utils.DatabaseFilter;
import rs.formuvia.database.utils.DatabaseParameter;
import rs.formuvia.database.utils.DatabaseTable;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.NotNullException;
import rs.formuvia.exceptions.UniqueException;
import rs.formuvia.quartz.dto.WebhookDTO;
import rs.formuvia.quartz.entity.Webhook;
import rs.formuvia.utils.StringUtils;

@Service
public class WebhookServiceImpl implements WebhookService {

	@Inject
	private DatabaseService databaseService;

	private ModelMapper modelMapper = new ModelMapper();

	@Override
	public DatabaseTable<WebhookDTO> getWebhookTable(DatabaseParameter databaseParameter, UUID jobId, UUID processId) {

		if (StringUtils.notNull(jobId))
			databaseParameter.getFilters().add(DatabaseFilter.valueOf("jobId", jobId.toString()));

		if (StringUtils.notNull(processId))
			databaseParameter.getFilters().add(DatabaseFilter.valueOf("processId", processId.toString()));

		return databaseService.createTable(databaseParameter, WebhookDTO.class);
	}

	@Override
	public String getRandomToken() {
		byte[] bytes = new byte[32];
		new SecureRandom().nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	@Override
	public WebhookDTO getUpdate(WebhookDTO itemWebhookDTO, Boolean isJob, Boolean isProcess) {
		Webhook jobItemWebhook = itemWebhookDTO.getId() == null ? new Webhook()
				: this.databaseService.findById(itemWebhookDTO.getId(), Webhook.class);

		if (StringUtils.isNull(itemWebhookDTO.getId()))
			itemWebhookDTO.setBearerToken(getRandomToken());
		else
			itemWebhookDTO.setBearerToken(jobItemWebhook.getBearerToken());

		if (isJob && StringUtils.isNull(itemWebhookDTO.getJobId()))
			throw new NotNullException(UniqueException.findFieldFromList(WebhookDTO.class, "jobId"));

		if (isProcess && StringUtils.isNull(itemWebhookDTO.getProcessId()))
			throw new NotNullException(UniqueException.findFieldFromList(WebhookDTO.class, "processId"));

		if (StringUtils.isNull(itemWebhookDTO.getId())) {

			if (itemWebhookDTO.getUseCertificate()) {
				if (StringUtils.isNull(itemWebhookDTO.getCertificate()))
					throw new NotNullException(UniqueException.findFieldFromList(WebhookDTO.class, "certificate"));
				itemWebhookDTO.setCertificate(readCertificate(itemWebhookDTO.getCertificate()));
			} else {
				itemWebhookDTO.setCertificate(null);
			}
		} else {
			if (itemWebhookDTO.getUseCertificate()) {
				if (StringUtils.isNull(itemWebhookDTO.getCertificate())
						&& StringUtils.isNull(jobItemWebhook.getCertificate()))
					throw new NotNullException(UniqueException.findFieldFromList(WebhookDTO.class, "certificate"));

				if (StringUtils.isNull(itemWebhookDTO.getCertificate())) {
					itemWebhookDTO.setCertificate(jobItemWebhook.getCertificate());
				} else {
					itemWebhookDTO.setCertificate(readCertificate(itemWebhookDTO.getCertificate()));
				}
			} else {
				itemWebhookDTO.setCertificate(null);
			}
		}

		this.modelMapper.map(itemWebhookDTO, jobItemWebhook);

		jobItemWebhook = this.databaseService.save(jobItemWebhook);

		return this.modelMapper.map(jobItemWebhook, WebhookDTO.class);
	}

	public static String readCertificate(String text) {
		if (text.contains("PRIVATE KEY"))
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "certificatePrivateKey", null);

		String base64 = text.replaceAll("-----(BEGIN|END) CERTIFICATE-----", "").replaceAll("\\s", "");
		byte[] der;
		try {
			der = Base64.getDecoder().decode(base64);
		} catch (IllegalArgumentException e) {
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "certificateNotBase64", null);
		}

		X509Certificate certificate;
		ByteArrayInputStream stream = new ByteArrayInputStream(der);
		try {
			certificate = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(stream);
		} catch (CertificateException e) {
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "certificateNotValid", null);
		}
		if (stream.available() > 0)
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "certificateNotValid", null);

		try {
			certificate.checkValidity();
		} catch (CertificateExpiredException | CertificateNotYetValidException e) {
			throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "certificateExpired",
					certificate.getNotAfter());
		}
		try {
			return Base64.getEncoder().encodeToString(certificate.getEncoded());
		} catch (CertificateEncodingException e) {
			throw new WebApplicationException(e);
		}
	}

	@Override
	public void getDelete(UUID id) {
		Webhook jobItemWebhook = this.databaseService.findById(id, Webhook.class);
		this.databaseService.delete(jobItemWebhook);

	}

}
