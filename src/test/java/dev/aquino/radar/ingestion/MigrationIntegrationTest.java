package dev.aquino.radar.ingestion;

import dev.aquino.radar.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MigrationIntegrationTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void cleanUp() {
		jdbcTemplate.execute("DELETE FROM procurement");
	}

	@Test
	void enforcesUniquePncpControlNumberAtDatabaseLevel() {
		String insertSql = """
				INSERT INTO procurement (
				    pncp_control_number, modality_id, object_description, updated_at, raw_payload
				) VALUES (
				    '95595120000195-1-000094/2026', 6, 'Objeto teste', '2026-12-01 00:00:03', '{}'::jsonb
				)
				""";

		jdbcTemplate.execute(insertSql);

		assertThatThrownBy(() -> jdbcTemplate.execute(insertSql))
				.isInstanceOf(DataIntegrityViolationException.class);
	}
}
