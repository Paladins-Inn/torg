/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationViews;
import de.paladinsinn.torg.core.content.systeminformationtest.SystemInformationTestApplication;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.metamodel.EntityType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Applies the changelog of the system information to PostgreSQL, validates the JPA mapping against it
 * ({@code ddl-auto=validate}), and runs the function end to end next to an entity of the application and the image
 * function (ADR-059).
 */
@Testcontainers
@SpringBootTest(classes = SystemInformationTestApplication.class, properties = {
        "torg.system-information.enabled=true",
        "torg.system-information.api-path=/admin/api/system-information",
        "torg.system-information.admin-authority=ROLE_SYSTEM_ADMIN",
        "spring.liquibase.change-log=classpath:db/changelog/system-information-test-master.yaml"})
@AutoConfigureMockMvc
class TorgSystemInformationIT {
    private static final SystemInformationCaller ADMIN = new SystemInformationCaller("admin", true);
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private SystemInformationQuery query;
    @Autowired
    private SystemInformationCommand command;
    @Autowired
    private SystemInformationBar bar;
    @Autowired
    private SystemInformationViews views;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        jdbc.update("DELETE FROM torg_system_information");
        bar.changed();
    }

    private static SystemInformationDraft draft(final String english, final OffsetDateTime start,
                                                final OffsetDateTime end) {
        var texts = new LinkedHashMap<String, String>();
        texts.put("en", english);
        texts.put("de", "Wartung");
        return new SystemInformationDraft(texts, start, end);
    }

    @Test
    void theEntitiesOfTheApplicationAndOfTheSharedFunctionsAreMapped() {
        Set<String> entities = entityManagerFactory.getMetamodel().getEntities().stream()
                .map(EntityType::getName).collect(Collectors.toSet());

        assertThat(entities).containsExactlyInAnyOrder("ImageEntity", "ProbeEntity", "SystemInformationEntity");
        assertThat(views).isNotNull();
    }

    @Test
    void liquibaseCreatedTheTablesWithTheirLabel() {
        assertThat(jdbc.queryForObject("SELECT labels FROM databasechangelog WHERE id = '2026-12-24-300-expand' "
                + "AND author = 'paladins-inn'", String.class)).isEqualTo("torg-content-1.2.0");
        assertThat(jdbc.queryForObject("SELECT data_type FROM information_schema.columns "
                + "WHERE table_name = 'torg_system_information' AND column_name = 'starts_at'", String.class))
                .isEqualTo("timestamp with time zone");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_indexes "
                + "WHERE indexname = 'uq_torg_system_information_current'", Integer.class)).isEqualTo(1);
    }

    @Test
    void theDatabaseAllowsOneCurrentMessageOnly() {
        var now = OffsetDateTime.now(ZoneOffset.UTC);
        var insert = "INSERT INTO torg_system_information (id, status, created, modified, version) "
                + "VALUES (?, 'CURRENT', ?, ?, 0)";
        jdbc.update(insert, UUID.randomUUID(), now, now);

        assertThatThrownBy(() -> jdbc.update(insert, UUID.randomUUID(), now, now))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO torg_system_information (id, status, created, modified, "
                + "version) VALUES (?, 'DRAFT', ?, ?, 0)", UUID.randomUUID(), now, now))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void replacingKeepsTheOldMessageAndStoresUtc() {
        var start = OffsetDateTime.parse("2026-12-24T00:00:00+01:00");
        var first = command.publish(draft("First", start, null), ADMIN);
        var second = command.publish(draft("Second", null, null), ADMIN);

        assertThat(query.findCurrent()).map(SystemInformation::getId).contains(second.getId());
        var history = query.findHistory(0, 10, ADMIN);
        assertThat(history.content()).extracting(SystemInformation::getId).containsExactly(first.getId());
        assertThat(history.content().getFirst().getTexts()).containsEntry("de", "Wartung");
        assertThat(jdbc.queryForObject("SELECT to_char(starts_at AT TIME ZONE 'UTC', 'YYYY-MM-DD HH24:MI:SS') "
                + "FROM torg_system_information WHERE id = ?", String.class, first.getId()))
                .isEqualTo("2026-12-23 23:00:00");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_system_information_text "
                + "WHERE system_information_id = ?", Integer.class, first.getId())).isEqualTo(2);
    }

    @Test
    void anEditNeedsTheCurrentVersionAndAMovedWindowReactivatesAnOldMessage() {
        var old = command.publish(draft("Old", null, OffsetDateTime.now(ZoneOffset.UTC).minusDays(1)), ADMIN);
        var current = command.publish(draft("Current", null, null), ADMIN);
        var archived = query.findById(old.getId(), ADMIN).orElseThrow();

        assertThatThrownBy(() -> command.edit(old.getId(), archived.getVersion() + 1, draft("x", null, null), ADMIN))
                .isInstanceOf(SystemInformationConflictException.class);
        var reactivated = command.edit(old.getId(), archived.getVersion(), draft("Old again", null, null), ADMIN);

        assertThat(reactivated.isCurrent()).isTrue();
        assertThat(reactivated.getVersion()).isGreaterThan(archived.getVersion());
        assertThat(query.findById(current.getId(), ADMIN).orElseThrow().isCurrent()).isFalse();
        assertThat(query.findCurrent()).map(SystemInformation::getId).contains(old.getId());
    }

    @Test
    void theBarFollowsAChangeOnThePodAtOnce() {
        assertThat(bar.forLocale(Locale.GERMAN)).isEmpty();

        command.publish(draft("**Maintenance**", null, null), ADMIN);
        assertThat(bar.forLocale(Locale.GERMAN)).map(SystemInformationBarView::html)
                .hasValueSatisfying(html -> assertThat(html).contains("Wartung"));
        assertThat(bar.forLocale(Locale.ENGLISH)).map(SystemInformationBarView::html)
                .hasValueSatisfying(html -> assertThat(html).contains("<strong>Maintenance</strong>"));

        command.withdraw(ADMIN);
        assertThat(bar.forLocale(Locale.GERMAN)).isEmpty();
        assertThat(query.findShown()).isEmpty();
    }

    @Test
    void theRestApiFollowsThePathAndTheAuthorityOfTheApplication() throws Exception {
        var admin = new TestingAuthenticationToken("jane", "n/a", "ROLE_SYSTEM_ADMIN");
        var otherAdmin = new TestingAuthenticationToken("joe", "n/a", "ROLE_ADMIN");
        var body = "{\"texts\":{\"en\":\"Maintenance\"},\"start\":\"2026-12-24T00:00:00Z\"}";

        mvc.perform(post("/admin/api/system-information").contentType(MEDIA_TYPE).content(body).principal(otherAdmin))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/api/system-information").contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(body)
                        .principal(admin))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        org.hamcrest.Matchers.startsWith("http://localhost/admin/api/system-information/")))
                .andExpect(jsonPath("$.start").value("2026-12-24T00:00:00Z"));
        mvc.perform(get("/admin/api/system-information/current").accept(MEDIA_TYPE).principal(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.texts.en").value("Maintenance"))
                .andExpect(jsonPath("$.status").value("current"));
        mvc.perform(delete("/admin/api/system-information/current").principal(admin))
                .andExpect(status().isNoContent());
        mvc.perform(get("/admin/api/system-information/history").accept(MEDIA_TYPE).principal(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/system-information/current").principal(admin)).andExpect(status().isNotFound());
    }

    @Test
    void textsInTheDefaultLanguageAreRequired() {
        assertThatThrownBy(() -> command.publish(new SystemInformationDraft(Map.of("de", "Wartung"), null, null),
                ADMIN)).hasMessageContaining("default language");
        assertThat(query.findCurrent()).isEmpty();
    }
}
