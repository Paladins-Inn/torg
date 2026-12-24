/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformationtest.SystemInformationTestApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The author column of the system information: the changeset, the mapping, and rows without an author (ADR-059). */
@Testcontainers
@SpringBootTest(classes = SystemInformationTestApplication.class, properties = {
        "torg.system-information.enabled=true",
        "torg.system-information.admin-authority=ROLE_SYSTEM_ADMIN",
        "spring.liquibase.change-log=classpath:db/changelog/system-information-test-master.yaml"})
class TorgSystemInformationAuthorIT {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Autowired
    private SystemInformationQuery query;
    @Autowired
    private SystemInformationCommand command;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        jdbc.update("DELETE FROM torg_system_information");
    }

    @Test
    void theExpandChangesetAddsANullableAuthorColumnWithItsLabel() {
        assertThat(jdbc.queryForObject("SELECT labels FROM databasechangelog WHERE id = '2026-12-24-301-expand' "
                + "AND author = 'paladins-inn'", String.class)).isEqualTo("torg-content-1.2.0");
        assertThat(jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns "
                + "WHERE table_name = 'torg_system_information' AND column_name = 'author'", String.class))
                .isEqualTo("YES");
    }

    @Test
    void theCreatorAndTheLastEditorAreStored() {
        var anna = new SystemInformationCaller("Anna Admin", true);
        var bert = new SystemInformationCaller("Bert Boss", true);
        var created = command.publish(new SystemInformationDraft(Map.of("en", "Text"), null, null), anna);

        assertThat(jdbc.queryForObject("SELECT author FROM torg_system_information WHERE id = ?", String.class,
                created.getId())).isEqualTo("Anna Admin");

        command.edit(created.getId(), created.getVersion(),
                new SystemInformationDraft(Map.of("en", "Changed"), null, null), bert);

        assertThat(query.findCurrent().orElseThrow().getAuthor()).isEqualTo("Bert Boss");
    }

    @Test
    void aRowFromBeforeTheColumnHasNoAuthor() {
        var now = OffsetDateTime.now(ZoneOffset.UTC);
        var id = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_system_information (id, status, created, modified, version) "
                + "VALUES (?, 'CURRENT', ?, ?, 0)", id, now, now);

        assertThat(query.findCurrent().orElseThrow().getAuthor()).isNull();
    }
}
