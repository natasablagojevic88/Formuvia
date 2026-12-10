package rs.formuvia.common.service.impl;

import java.net.HttpURLConnection;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.CertificateEncodingException;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.UUID;

import org.jvnet.hk2.annotations.Service;
import org.quartz.JobExecutionException;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import rs.formuvia.bpm.utils.ExecuteProcess;
import rs.formuvia.common.service.ExecuteWebhookService;
import rs.formuvia.database.service.DatabaseService;
import rs.formuvia.exceptions.CommonException;
import rs.formuvia.exceptions.WebhookUnauthorizeException;
import rs.formuvia.quartz.dto.WebhookDTO;
import rs.formuvia.quartz.jobs.ReportJob;
import rs.formuvia.utils.StaticData;
import rs.formuvia.utils.StringUtils;

@Service
public class ExecuteWebhookServiceImpl implements ExecuteWebhookService {

	@Context
	private HttpServletRequest httpServletRequest;

	private static final String AUTH_HEADER = "Authorization";
	private static final String AUTH_HEADER_PREFIX = "Bearer ";
	private static final String WEBHOOK_HEADER_CERT = "webhook.cert.header";
	private static final String CERT_ATTRIBUTE = "jakarta.servlet.request.X509Certificate";

	@Inject
	private DatabaseService databaseService;

	@Override
	public void getExecute(UUID id, UUID dataId) {
		WebhookDTO jobItemWebhookDTO = StaticData.webhooks.stream().filter(a -> a.getId().equals(id)).findFirst().get();

		WebhookDTO webhook = StaticData.webhooks.stream().filter(a -> a.getId().equals(id)).findFirst()
				.orElseThrow(WebhookUnauthorizeException::new);
		checkTokenAndCertitifcate(httpServletRequest, webhook.getBearerToken(), webhook.getUseCertificate(),
				webhook.getCertificate());
		if (StringUtils.notNull(jobItemWebhookDTO.getJobId())) {
			ReportJob reportJob = new ReportJob(jobItemWebhookDTO.getJobId(), jobItemWebhookDTO.getJobReportId(),
					jobItemWebhookDTO.getJobModelId());
			try {
				reportJob.execute(null);
			} catch (JobExecutionException e) {
				throw new WebApplicationException(e);
			}
		}

		if (StringUtils.notNull(jobItemWebhookDTO.getProcessId())) {
			if (StringUtils.isNull(dataId)) {
				throw new CommonException(HttpURLConnection.HTTP_BAD_REQUEST, "noDataField", null);
			}

			ExecuteProcess executeProcess = new ExecuteProcess(httpServletRequest, jobItemWebhookDTO.getProcessId(),
					dataId, false);
			this.databaseService.executeQuery(executeProcess);
		}

	}

	public static void checkTokenAndCertitifcate(HttpServletRequest httpServletRequest, String bearerToken,
			Boolean useCertificate, String certificate) {
		String authorization = httpServletRequest.getHeader(AUTH_HEADER);
		if (!StringUtils.hasText(authorization) || !authorization.startsWith(AUTH_HEADER_PREFIX))
			throw new WebhookUnauthorizeException();

		if (!same(authorization.substring(AUTH_HEADER_PREFIX.length()), bearerToken))
			throw new WebhookUnauthorizeException();

		if (Boolean.TRUE.equals(useCertificate) && !same(callerCertificate(httpServletRequest), certificate))
			throw new WebhookUnauthorizeException();

	}

	private static String callerCertificate(HttpServletRequest httpServletRequest) {
		try {
			String header = StaticData.appProperties.getProperty(WEBHOOK_HEADER_CERT).trim();
			String value = header.isEmpty() ? null : httpServletRequest.getHeader(header);
			if (StringUtils.hasText(value)) {
				String text = URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
				return WebhookServiceImpl.readCertificate(text.split(",")[0]);
			}

			X509Certificate[] chain = (X509Certificate[]) httpServletRequest.getAttribute(CERT_ATTRIBUTE);
			if (chain == null || chain.length == 0)
				return null;
			return WebhookServiceImpl.readCertificate(Base64.getEncoder().encodeToString(chain[0].getEncoded()));
		} catch (CommonException | CertificateEncodingException | IllegalArgumentException e) {
			return null;
		}
	}

	private static boolean same(String a, String b) {
		if (a == null || b == null)
			return false;
		return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
	}

}
