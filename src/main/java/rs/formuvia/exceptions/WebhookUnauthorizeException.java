package rs.formuvia.exceptions;

import jakarta.ws.rs.WebApplicationException;

public class WebhookUnauthorizeException extends WebApplicationException {

	private static final long serialVersionUID = 1L;

	public WebhookUnauthorizeException() {
		super("webhookUnauthorized");
	}

}
