package com.oralai.academic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class AcademicMigrationUpgradeTest {
    @Container
    static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("academic_upgrade_test")
            .withUsername("academic")
            .withPassword("academic");

    @Test
    void preservesExistingQuestionsAndDefaultsTheirNewStatusToActive() throws Exception {
        Flyway.configure()
                .dataSource(DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword())
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("2"))
                .load()
                .migrate();

        UUID subjectId = UUID.randomUUID();
        UUID questionId = UUID.randomUUID();
        try (Connection connection = DriverManager.getConnection(
                        DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword());
                PreparedStatement subject = connection.prepareStatement(
                        "INSERT INTO subjects (id, code, name) VALUES (?, ?, ?)");
                PreparedStatement question = connection.prepareStatement(
                        "INSERT INTO questions (id, subject_id, content, question_type, difficulty, points) "
                                + "VALUES (?, ?, ?, ?, ?, ?)")) {
            subject.setObject(1, subjectId);
            subject.setString(2, "EXISTING");
            subject.setString(3, "Existing subject");
            subject.executeUpdate();

            question.setObject(1, questionId);
            question.setObject(2, subjectId);
            question.setString(3, "Existing question");
            question.setString(4, "ESSAY");
            question.setString(5, "MEDIUM");
            question.setBigDecimal(6, new java.math.BigDecimal("1.00"));
            question.executeUpdate();
        }

        Flyway.configure()
                .dataSource(DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();

        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword()));
        assertEquals("ACTIVE", jdbc.queryForObject(
                "SELECT status FROM questions WHERE id = ?", String.class, questionId));
        assertNotNull(jdbc.queryForObject(
                "SELECT to_regclass('learning_outcomes')", String.class));
    }
}
