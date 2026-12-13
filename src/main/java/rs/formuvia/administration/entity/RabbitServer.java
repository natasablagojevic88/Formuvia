package rs.formuvia.administration.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "rabbit_server", uniqueConstraints = @UniqueConstraint(columnNames = {
		"name" }, name = "rabbit_server_name_unique"))
public class RabbitServer {

	public RabbitServer(UUID id) {
		this.id = id;
	}

	@Id
	private UUID id;

	@Column(nullable = false)
	private String name;

	@Column(nullable = false)
	private String host;

	@Column(nullable = false)
	private Integer port;

	@Column(name = "virtual_host", nullable = false)
	private String virtualHost;

	@Column(nullable = false)
	private String username;

	@Column(nullable = false)
	private String password;

	@Column(name = "use_tls", nullable = false)
	private Boolean useTls;

}
