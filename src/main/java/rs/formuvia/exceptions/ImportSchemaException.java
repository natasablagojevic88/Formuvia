package rs.formuvia.exceptions;

import jakarta.ws.rs.WebApplicationException;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class ImportSchemaException extends WebApplicationException {

	private static final long serialVersionUID = 1L;

	private final String part;
	private final String code;
	private final String errorMessage;

	public ImportSchemaException(String part, String code, String errorMessage) {
		super(errorMessage);
		this.part = part;
		this.code = code;
		this.errorMessage = errorMessage;
	}

}
