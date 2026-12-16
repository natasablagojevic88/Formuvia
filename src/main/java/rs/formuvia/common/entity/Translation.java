package rs.formuvia.common.entity;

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
@Table(name = "translation", uniqueConstraints = @UniqueConstraint(columnNames = {
		"code" }, name = "translation_unique_code"))
public class Translation {

	@Id
	private UUID id;

	@Column(nullable = false)
	private String code;

	@Column
	private String eng;

	@Column(name = "sr_cyr")
	private String srCyr;

	@Column(name = "sr_latn")
	private String srLatn;
}
