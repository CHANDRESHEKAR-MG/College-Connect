package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

class FlywayMigrationTest {

    @Test
    void allMigrationsApplyToAFreshH2Database() throws Exception {
        String url = "jdbc:h2:mem:collegeconnect-migration-" + UUID.randomUUID()
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        Flyway flyway = Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration")
                .load();

        flyway.migrate();

        String[] appliedVersions = Arrays.stream(flyway.info().applied())
                .map(migration -> migration.getVersion().getVersion())
                .toArray(String[]::new);
        assertThat(appliedVersions).containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9", "10");

        try (Connection connection = DriverManager.getConnection(url, "sa", "");
                Statement statement = connection.createStatement();
                ResultSet columns = statement.executeQuery(
                        "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                                + "WHERE TABLE_NAME = 'WHATSAPP_WEBHOOK_EVENT' "
                                + "AND COLUMN_NAME IN ('PAYLOAD_JSON', 'PROCESSING_STATUS', "
                                + "'PROCESSING_ATTEMPTS', 'PROCESSING_ERROR', 'PROCESSED_AT')")) {
            assertThat(columns.next()).isTrue();
            assertThat(columns.getInt(1)).isEqualTo(5);
        }

        try (Connection connection = DriverManager.getConnection(url, "sa", "");
                Statement statement = connection.createStatement();
                ResultSet column = statement.executeQuery(
                        "SELECT IS_NULLABLE FROM INFORMATION_SCHEMA.COLUMNS "
                                + "WHERE TABLE_NAME = 'NOTIFICATION_OUTBOX' AND COLUMN_NAME = 'PARENT_ID'")) {
            assertThat(column.next()).isTrue();
            assertThat(column.getString(1)).isEqualTo("YES");
        }

        try (Connection connection = DriverManager.getConnection(url, "sa", "");
                Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "INSERT INTO user_account "
                            + "(id, login_identifier, password_hash, role, status) "
                            + "VALUES (1, 'migration-test', 'hash', 'STUDENT', 'ACTIVE')");
            statement.executeUpdate("INSERT INTO department (id, name) VALUES (1, 'Migration Test')");
            statement.executeUpdate("INSERT INTO programme (id, department_id, name) "
                    + "VALUES (1, 1, 'Migration Test')");
            statement.executeUpdate("INSERT INTO academic_year "
                    + "(id, name, start_date, end_date) "
                    + "VALUES (1, 'Migration Test', DATE '2026-01-01', DATE '2026-12-31')");
            statement.executeUpdate("INSERT INTO semester "
                    + "(id, academic_year_id, name, start_date, end_date) "
                    + "VALUES (1, 1, 'Migration Test', DATE '2026-01-01', DATE '2026-12-31')");
            statement.executeUpdate("INSERT INTO section "
                    + "(id, programme_id, semester_id, name) VALUES (1, 1, 1, 'Migration Test')");
            statement.executeUpdate("INSERT INTO student_profile "
                    + "(id, account_id, college_identifier, programme_id, section_id, display_name, status) "
                    + "VALUES (1, 1, 'MIGRATION-TEST', 1, 1, 'Migration Test', 'ACTIVE')");
            statement.executeUpdate("INSERT INTO notification_outbox "
                    + "(student_id, parent_id, source_type, source_id, template_name, payload_json, "
                    + "idempotency_key, status, attempt_count, created_at, updated_at) "
                    + "VALUES (1, NULL, 'ATTENDANCE', 1, 'TPL-ATT-ABSENT', '{}', "
                    + "'migration-test:no-parent', 'SKIPPED_NO_OPTIN', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
        }

        try (Connection connection = DriverManager.getConnection(url, "sa", "");
                Statement statement = connection.createStatement();
                ResultSet preferences =
                        statement.executeQuery("SELECT category FROM notification_default_preference")) {
            Set<String> categories = new java.util.HashSet<>();
            while (preferences.next()) {
                categories.add(preferences.getString(1));
            }
            assertThat(categories).hasSize(10).contains("ALL_MESSAGES", "ATTENDANCE_ABSENT", "SEE");
        }

        try (Connection connection = DriverManager.getConnection(url, "sa", "");
                Statement statement = connection.createStatement();
                ResultSet initialization = statement.executeQuery(
                        "SELECT COUNT(*) FROM dev_admin_password_initialization "
                                + "WHERE initialization_key = 'ADMIN_TEST_PASSWORD' "
                                + "AND initialized_at IS NULL")) {
            assertThat(initialization.next()).isTrue();
            assertThat(initialization.getInt(1)).isEqualTo(1);
        }
    }
}
