/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.codex.domain.access.PublicSpell;
import de.paladinsinn.torg.codex.domain.access.PublicTeaser;
import de.paladinsinn.torg.codex.events.PublicationUpdatedV1;
import de.paladinsinn.torg.codex.events.SpellCreatedV1;
import de.paladinsinn.torg.codex.events.SpellUpdatedV1;
import de.paladinsinn.torg.codex.events.TeaserCreatedV1;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The events of the catalog entries besides factions and cosms, from the editor to the published event (ADR-003,
 * ADR-019): an anonymous reader's view, the teaser of a locked entry, the time to live, and the repetition.
 */
@RecordApplicationEvents
class CatalogEntryEventsIT extends EditorialTestSupport {
    private static final String API = "/api/admin/catalog/spells";
    private static final String CORE = "core-rulebook";
    private static final String BOOK = "syn-entry-events";
    private static final String SECRET = "SYN-ENTRY-SECRET";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ApplicationEvents events;
    private MockMvc mvc;
    private final List<String> spells = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        for (String codexId : List.of(CORE, BOOK)) {
            jdbc.update("INSERT INTO torg_publication (id, codex_id, name, primary_product_id) SELECT ?, ?, ?, 4711 "
                            + "WHERE NOT EXISTS (SELECT 1 FROM torg_publication WHERE codex_id = ?)",
                    fixtureId("entry-events", codexId), codexId, "SYN " + codexId, codexId);
        }
    }

    @AfterEach
    void cleanUp() {
        for (String spell : spells) {
            jdbc.update("DELETE FROM torg_editorial_audit WHERE target_id = ?::uuid", spell);
            jdbc.update("DELETE FROM torg_spell_products WHERE spell_id = ?::uuid", spell);
            jdbc.update("DELETE FROM torg_spell WHERE id = ?::uuid", spell);
        }
        for (String codexId : List.of(CORE, BOOK)) {
            jdbc.update("DELETE FROM torg_publication WHERE id = ?", fixtureId("entry-events", codexId));
        }
    }

    private MockHttpServletResponse perform(final MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + accessToken("entry-events-chief",
                "entry-events-chief", List.of(CHIEF))).accept(MEDIA_TYPE)).andReturn().getResponse();
    }

    private UUID create(final String name, final String publications, final String text) throws Exception {
        var created = perform(post(API).contentType(MEDIA_TYPE).content("{\"values\":{\"name\":\"" + name
                + "\",\"publications\":[" + publications + "],\"text\":\"" + text + "\"}}"));
        assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
        String id = JsonPath.read(created.getContentAsString(), "$.record.id");
        spells.add(id);
        return UUID.fromString(id);
    }

    @Test
    void aNewSpellIsSentAsAnAnonymousReaderSeesItAndALockedOneWithItsTeaser() throws Exception {
        UUID open = create("SYN Open Spell", "\"" + CORE + "\",\"" + BOOK + "\"",
                "Free. <IF:" + BOOK + ">" + SECRET + "</IF>");
        UUID locked = create("SYN Locked Spell", "\"" + BOOK + "\"", SECRET);

        assertThat(events.stream(SpellCreatedV1.class)).extracting(SpellCreatedV1::data).extracting(PublicSpell::id,
                PublicSpell::restricted, PublicSpell::text).containsExactly(
                org.assertj.core.groups.Tuple.tuple(open, false, null),
                org.assertj.core.groups.Tuple.tuple(locked, true, null));
        assertThat(events.stream(SpellCreatedV1.class)).allSatisfy(event -> {
            assertThat(event.timeToLive()).isEqualTo(Duration.ofHours(24));
            assertThat(event.toString()).doesNotContain(SECRET);
        });
        assertThat(events.stream(TeaserCreatedV1.class)).singleElement().extracting(TeaserCreatedV1::data)
                .isEqualTo(new PublicTeaser(locked, "SYN Locked Spell", "spell", List.of(new PublicTeaser.Product(BOOK,
                        "SYN " + BOOK, "https://www.drivethrurpg.com/product/4711"))));
    }

    @Test
    void chiefEditorsSendTheOtherAreasAgainToo() throws Exception {
        UUID spell = create("SYN Again Spell", "\"" + CORE + "\"", "Free text.");
        var session = browserLogin(mvc, "entry-events-repeat", List.of(CHIEF));
        events.clear();

        assertThat(mvc.perform(post("/admin/catalog-events").session(session).with(csrf())).andReturn().getResponse()
                .getStatus()).isEqualTo(303);

        assertThat(events.stream(SpellUpdatedV1.class)).filteredOn(event -> event.data().id().equals(spell))
                .singleElement().satisfies(event -> assertThat(event.data().text()).isEqualTo("Free text."));
        assertThat(events.stream(PublicationUpdatedV1.class)).extracting(event -> event.data().codexId())
                .contains(CORE, BOOK);
    }
}
