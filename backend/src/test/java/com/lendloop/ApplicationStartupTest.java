package com.lendloop;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The whole application starts on a real PostgreSQL: Flyway runs every migration and
 * Hibernate validates that the entities match the tables.
 */
class ApplicationStartupTest extends IntegrationTest {

    @Test
    void migrationsRunAndReferenceDataIsLoaded() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM categories", Integer.class)).isEqualTo(10);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM departments WHERE academic", Integer.class)).isEqualTo(10);
    }

    @Test
    void databaseRulesBackUpTheApplication() {
        jdbc.update("INSERT INTO admin_actions (admin_id, action, reason) VALUES (1, 'WARN', 'Test entry')");
        assertThatThrownBy(() -> jdbc.update("UPDATE admin_actions SET reason = 'changed'")).hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM admin_actions")).hasMessageContaining("append-only");

        // a student account must have a roll number
        assertThatThrownBy(() -> jdbc.update("INSERT INTO users (full_name, email, password_hash) VALUES ('X', 'x@x.test', 'h')"))
                .hasMessageContaining("users_student_has_roll");
    }
}
