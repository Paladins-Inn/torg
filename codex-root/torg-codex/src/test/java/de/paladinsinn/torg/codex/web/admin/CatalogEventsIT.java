/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.events.CosmCreatedV1;
import de.paladinsinn.torg.codex.events.CosmData;
import de.paladinsinn.torg.codex.events.CosmUpdatedV1;
import de.paladinsinn.torg.codex.events.FactionCreatedV1;
import de.paladinsinn.torg.codex.events.FactionData;
import de.paladinsinn.torg.codex.events.FactionDeletedV1;
import de.paladinsinn.torg.codex.events.FactionUpdatedV1;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The events of the factions and cosms from the editor to the published event (ADR-003, ADR-019): created, updated, and
 * deleted, never with bound text, and the repetition for chief editors and administrators only (ADR-025).
 */
@RecordApplicationEvents
class CatalogEventsIT extends EditorialTestSupport {
    private static final String CATALOG = "/admin/catalog/";
    private static final String REPEAT = "/admin/catalog-events";
    private static final String CORE = "core-rulebook";
    private static final String AYSLE = "sourcebook-aysle";
    private static final String TEXT = "SYN bound passage";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ApplicationEvents events;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        for (String codexId : List.of(CORE, AYSLE)) {
            jdbc.update("INSERT INTO torg_publication (id, codex_id, name, primary_product_id) SELECT ?, ?, ?, 1 "
                            + "WHERE NOT EXISTS (SELECT 1 FROM torg_publication WHERE codex_id = ?)",
                    fixtureId("catalog-events", codexId), codexId, "SYN " + codexId, codexId);
        }
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM torg_faction WHERE slug LIKE 'syn-events-%'");
        jdbc.update("DELETE FROM torg_cosm_products WHERE cosm_id IN (SELECT id FROM torg_cosm WHERE slug LIKE "
                + "'syn-events-%')");
        jdbc.update("DELETE FROM torg_cosm WHERE slug LIKE 'syn-events-%'");
        for (String codexId : List.of(CORE, AYSLE)) {
            jdbc.update("DELETE FROM torg_publication WHERE id = ?", fixtureId("catalog-events", codexId));
        }
    }

    private MockHttpServletResponse perform(final MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    private UUID save(final MockHttpSession session, final String path, final String... values) throws Exception {
        var request = post(CATALOG + path).session(session).with(csrf());
        for (int i = 0; i < values.length; i += 2) {
            request.param(values[i], values[i + 1]);
        }
        var response = perform(request);
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(303);
        String location = response.getRedirectedUrl();
        return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
    }

    private <T> List<T> sent(final Class<T> type) {
        return events.stream(type).toList();
    }

    @Test
    void theChangesOfAFactionAreSentAndDifferBetweenFreeAndBoundFactions() throws Exception {
        var chief = browserLogin(mvc, "catalog-events-chief", List.of(CHIEF));
        UUID free = save(chief, "factions", "values.slug", "syn-events-free", "values.name", "SYN Free", "values.text",
                "Free text.");
        UUID bound = save(chief, "factions", "values.slug", "syn-events-bound", "values.name", "SYN Bound",
                "values.publications", AYSLE, "values.systemName", TEXT, "values.text", TEXT);
        save(chief, "factions/" + free, "revision", "0", "values.text", "Free. <IF:" + AYSLE + ">" + TEXT + "</IF>");
        assertThat(perform(post(CATALOG + "factions/" + bound + "/delete").session(chief).with(csrf())
                .param("revision", "0")).getStatus()).isEqualTo(303);

        assertThat(sent(FactionCreatedV1.class)).extracting(FactionCreatedV1::data).containsExactly(
                new FactionData(free, 0, null, "syn-events-free", "SYN Free", false, "core-earth", null, "Free text.",
                        List.of(CORE), null, null, null),
                new FactionData(bound, 0, null, "syn-events-bound", "SYN Bound", true, null, null, null, List.of(AYSLE),
                        null, null, null));
        assertThat(sent(FactionUpdatedV1.class)).singleElement().satisfies(event -> assertThat(event.data())
                .returns(1L, FactionData::revision).returns(null, FactionData::description));
        assertThat(sent(FactionDeletedV1.class)).singleElement().satisfies(event -> {
            assertThat(event.data()).returns(bound, FactionData::id).returns(1L, FactionData::revision)
                    .returns(true, FactionData::restricted);
            assertThat(event.data().deleted()).isNotNull();
        });
        assertThat(events.stream(CloudEventSubject.class).map(Object::toString)).hasSize(4)
                .noneMatch(event -> event.contains(TEXT));
    }

    @Test
    void aCosmIsSentWithoutItsTexts() throws Exception {
        var chief = browserLogin(mvc, "catalog-events-cosm", List.of(CHIEF));
        UUID cosm = save(chief, "cosms", "values.slug", "syn-events-cosm", "values.name", "SYN Cosm",
                "values.publications", CORE, "values.text", TEXT, "values.worldLaws", TEXT);
        save(chief, "cosms/" + cosm, "revision", "0", "values.name", "SYN Cosm II");

        assertThat(sent(CosmCreatedV1.class)).containsExactly(new CosmCreatedV1(new CosmData(cosm, 0, "syn-events-cosm",
                "SYN Cosm")));
        assertThat(sent(CosmUpdatedV1.class)).containsExactly(new CosmUpdatedV1(new CosmData(cosm, 1, "syn-events-cosm",
                "SYN Cosm II")));
    }

    @Test
    void chiefEditorsAndAdministratorsSendEverythingAgain() throws Exception {
        var chief = browserLogin(mvc, "catalog-events-repeat", List.of(CHIEF));
        UUID bound = save(chief, "factions", "values.slug", "syn-events-again", "values.name", "SYN Again",
                "values.publications", AYSLE, "values.text", TEXT);
        UUID cosm = save(chief, "cosms", "values.slug", "syn-events-again", "values.name", "SYN Again",
                "values.publications", CORE, "values.text", TEXT);

        for (var session : List.of(chief, browserLogin(mvc, "catalog-events-admin", List.of(ADMIN)))) {
            events.clear();
            var page = perform(get(REPEAT).session(session));
            assertThat(page.getStatus()).isEqualTo(200);
            assertThat(page.getContentAsString()).contains("id=\"catalog-events-send\"")
                    .contains("id=\"admin-catalog-events\"");
            assertThat(perform(post(REPEAT).session(session)).getStatus()).as("without a CSRF token").isEqualTo(403);

            var sent = perform(post(REPEAT).session(session).with(csrf()));

            assertThat(sent.getStatus()).isEqualTo(303);
            assertThat(sent.getRedirectedUrl()).isEqualTo(REPEAT);
            assertThat(sent(FactionUpdatedV1.class)).extracting(event -> event.data().id()).contains(bound);
            assertThat(sent(CosmUpdatedV1.class)).extracting(event -> event.data().id()).contains(cosm);
            assertThat(perform(get(REPEAT).session(session)).getContentAsString())
                    .contains("All factions and cosms are sent again.");
        }
        assertThat(jdbc.queryForObject("SELECT editorial_revision FROM torg_faction WHERE id = ?", Long.class, bound))
                .as("the entry did not change").isZero();
    }

    @Test
    void anEditorOfAPublicationMaySendNothingAgain() throws Exception {
        var editor = browserLogin(mvc, "catalog-events-editor", List.of(editorRole(AYSLE)));

        assertThat(perform(get(REPEAT).session(editor)).getStatus()).isEqualTo(403);
        assertThat(perform(post(REPEAT).session(editor).with(csrf())).getStatus()).isEqualTo(403);
        assertThat(perform(get(CATALOG + "factions").session(editor)).getContentAsString())
                .doesNotContain("admin-catalog-events");
        assertThat(sent(FactionUpdatedV1.class)).isEmpty();
    }

    @Test
    void anAnonymousReaderReachesNeitherThePageNorTheAction() throws Exception {
        assertThat(perform(get(REPEAT)).getStatus()).isIn(302, 401, 403);
        assertThat(perform(post(REPEAT).with(csrf())).getStatus()).isIn(302, 401, 403);
        assertThat(sent(FactionUpdatedV1.class)).isEmpty();
    }
}
