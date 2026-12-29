/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.codex;

import de.paladinsinn.torg.core.events.autoconfigure.TorgEventsProperties;
import de.paladinsinn.torg.dcis.TestImages;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.api.controller.CatalogReferenceApiController;
import de.paladinsinn.torg.dcis.api.dto.CosmDto;
import de.paladinsinn.torg.dcis.api.dto.FactionDto;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChangeQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The factions and the cosms of the Torg Codex in the real application (ADR-003, ADR-043, ADR-066): from the received event to
 * the table, the history, and the change log, without an author. No test contacts another server. All data is synthetic
 * and removed after each test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CodexCatalogIT {
    private static final UUID FACTION = UUID.fromString("5e000000-0012-4000-8000-0000000000a1");
    private static final UUID COSM = UUID.fromString("5e000000-0011-4000-8000-0000000000a1");
    private static final String SLUG = "syn-codex-faction";
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));

    @Autowired
    private ApplicationEventPublisher events;
    @Autowired
    private FactionPersistencePort factions;
    @Autowired
    private FactionImageCommand images;
    @Autowired
    private OperativeCommand operatives;
    @Autowired
    private OperativeQuery operativeQuery;
    @Autowired
    private CatalogReferenceApiController catalog;
    @Autowired
    private TorgEventsProperties properties;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private HistoryChangeQuery changes;
    @Autowired
    private WebApplicationContext context;

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM dcis_operative WHERE faction_slug = ?", SLUG);
        jdbc.update("DELETE FROM dcis_faction_xp WHERE faction_id = ?", FACTION);
        jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", FACTION);
        jdbc.update("DELETE FROM dcis_faction WHERE id = ?", FACTION);
        jdbc.update("DELETE FROM dcis_cosm WHERE id = ?", COSM);
    }

    private static FactionData data(final long revision, final String name, final String cosm, final String logo) {
        return new FactionData(FACTION, revision, SLUG, name, false, cosm, "SYN system", "Uses [shock].", logo, null, null);
    }

    private Faction stored() {
        return factions.findById(FACTION).orElseThrow();
    }

    private List<Map<String, Object>> history() {
        return jdbc.queryForList("SELECT h.data, h.creator_profile_id, r.actor_profile_id FROM history_entry h"
                + " JOIN torg_revision r ON r.id = h.revision WHERE h.owner_id = ? ORDER BY h.created", FACTION);
    }

    @Test
    void theEventsOfTheTorgCodexKeepTheFactionsAndTheCosms() {
        events.publishEvent(new CosmCreatedV1(new CosmData(COSM, 1, "syn-cosm", "SYN Cosm of the Codex")));
        // The address is private, so the import refuses it; the texts are stored all the same.
        events.publishEvent(new FactionCreatedV1(data(1, "SYN Faction", "syn-cosm", "https://10.0.0.1/images/1")));

        assertThat(stored()).satisfies(faction -> {
            assertThat(faction.getName()).isEqualTo("SYN Faction");
            assertThat(faction.getDescription()).isEqualTo("Uses shock.");
            assertThat(faction.getCosmId()).isEqualTo(COSM);
            assertThat(faction.getLogo()).isNull();
        });
        assertThat(catalog.cosms()).contains(new CosmDto("syn-cosm", "SYN Cosm of the Codex"));
        assertThat(catalog.factions()).extracting(FactionDto::slug).contains(SLUG);

        events.publishEvent(new FactionUpdatedV1(data(2, "SYN Renamed", "syn-cosm", null)));
        events.publishEvent(new FactionUpdatedV1(data(1, "SYN Older", "syn-cosm", null)));
        events.publishEvent(new FactionUpdatedV1(data(2, "SYN Renamed", "syn-cosm", null)));
        assertThat(stored().getName()).isEqualTo("SYN Renamed");
        assertThat(history()).extracting(entry -> entry.get("data")).containsExactly("Created faction", "Modified faction");
        assertThat(history()).allSatisfy(entry -> assertThat(entry).containsEntry("creator_profile_id", null)
                .containsEntry("actor_profile_id", null));

        events.publishEvent(new CosmDeletedV1(new CosmData(COSM, 2, "syn-cosm", "SYN Cosm of the Codex")));
        assertThat(catalog.cosms()).extracting(CosmDto::slug).doesNotContain("syn-cosm").contains("core-earth");
        assertThat(jdbc.queryForObject("SELECT name FROM dcis_cosm WHERE id = ?", String.class, COSM))
                .as("a deleted cosm stays readable").isEqualTo("SYN Cosm of the Codex");
    }

    @Test
    void aFactionWithActiveOperativesIsWithdrawnAndKeepsItsOperativesAndItsXp() {
        events.publishEvent(new FactionCreatedV1(data(1, "SYN Faction", "tharkold", null)));
        jdbc.update("INSERT INTO dcis_faction_xp (faction_id, version, created, balance) VALUES (?, 0, now(), 42)", FACTION);
        Operative operative = operatives.save(SLUG, operativeQuery.newOperative(SLUG, null).toBuilder()
                .name("SYN Operative").build(), ORGA);

        events.publishEvent(new FactionDeletedV1(data(2, "SYN Faction", "tharkold", null)));

        assertThat(stored().isWithdrawn()).isTrue();
        assertThat(catalog.factions()).extracting(FactionDto::slug).doesNotContain(SLUG);
        assertThatThrownBy(() -> operatives.save(SLUG, operativeQuery.newOperative(SLUG, null).toBuilder()
                .name("SYN Late").build(), ORGA)).isInstanceOf(UnknownFactionException.class);
        assertThat(operatives.save(SLUG, operativeQuery.findByIdForRequest(operative.getId(), null).orElseThrow()
                .toBuilder().occupation("SYN pilot").build(), ORGA).getOccupation()).isEqualTo("SYN pilot");

        operatives.retire(SLUG, operative.getId(), ORGA);
        events.publishEvent(new FactionDeletedV1(data(2, "SYN Faction", "tharkold", null)));
        assertThat(stored().isDeleted()).isTrue();
        assertThat(jdbc.queryForObject("SELECT balance FROM dcis_faction_xp WHERE faction_id = ?", Integer.class, FACTION))
                .isEqualTo(42);
        assertThat(history()).extracting(entry -> entry.get("data"))
                .containsExactly("Created faction", "Withdrew faction", "Deleted faction");
    }

    @Test
    void theCallerOfTheEventsStoresAndRemovesAnImageWithoutAnOwner() {
        events.publishEvent(new FactionCreatedV1(data(1, "SYN Faction", "tharkold", null)));
        images.changeImages(FACTION, List.of(FactionImageChange.upload(FactionImageKind.LOGO, TestImages.png(48, 16),
                null)), null, CodexCatalogEventListener.CALLER);
        UUID logo = stored().getLogo().imageId();

        // The Torg Codex has no logo, so the next event removes it.
        events.publishEvent(new FactionUpdatedV1(data(1, "SYN Faction", "tharkold", null)));

        assertThat(stored().getLogo()).isNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_image WHERE id = ?", Integer.class, logo)).isZero();
    }

    @Test
    void theSubscriptionReadsTheEventsOfTheTorgCodex() {
        var subscription = properties.getSubscriptions().get("codex-events");

        assertThat(properties.getPackages()).contains(CodexCatalogEventListener.class.getPackageName());
        assertThat(subscription.getExchange()).isEqualTo("torg-codex.events");
        assertThat(subscription.effectiveQueue("codex-events", "dcis")).isEqualTo("dcis.codex-events");
        assertThat(subscription.getRoutingKeys()).containsExactly("torg-codex.faction.#", "torg-codex.cosm.#");
        properties.validate("dcis");
    }

    /** The text that the faction had while it was free shows nowhere while it is bound (ADR-043). */
    @Test
    void theFreeTextShowsNowhereWhileTheFactionIsBound() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        events.publishEvent(new FactionCreatedV1(data(1, "SYN Faction", "tharkold", null)));
        assertThat(shown(mvc)).allSatisfy(answer -> assertThat(answer).contains("Uses shock."));

        events.publishEvent(new FactionUpdatedV1(new FactionData(FACTION, 2, SLUG, "SYN Faction", true, null, null, null,
                null, null, null)));

        assertThat(shown(mvc)).hasSize(4).allSatisfy(answer -> assertThat(answer).contains("SYN Faction")
                .doesNotContain("Uses shock.", "SYN system"));
        assertThat(comparisons()).isNotEmpty().allSatisfy(values -> assertThat(values)
                .doesNotContain("Uses shock.", "SYN system", "tharkold"));

        events.publishEvent(new FactionUpdatedV1(data(3, "SYN Faction", "tharkold", null)));

        assertThat(stored().getCosm()).isEqualTo("tharkold");
        assertThat(shown(mvc)).allSatisfy(answer -> assertThat(answer).contains("Uses shock."));
        assertThat(comparisons()).anySatisfy(values -> assertThat(values).contains("Uses shock."));
    }

    /** The page and the REST representation of the faction for a visitor and for an admin. */
    private List<String> shown(final MockMvc mvc) throws Exception {
        List<String> answers = new ArrayList<>();
        for (String path : List.of("/factions/" + SLUG, "/api/faction/" + SLUG)) {
            answers.add(mvc.perform(get(path)).andReturn().getResponse().getContentAsString());
            answers.add(mvc.perform(get(path).with(user("syn-admin").roles("ADMIN"))).andReturn().getResponse()
                    .getContentAsString());
        }
        return answers;
    }

    /** The values before and after every history entry, as an admin sees them. */
    private List<String> comparisons() {
        return jdbc.queryForList("SELECT id FROM history_entry WHERE owner_id = ? ORDER BY created", UUID.class, FACTION)
                .stream().map(entry -> changes.changes(HistoryOwner.of(stored()), entry,
                        new OperativeCaller("admin", Set.of("ADMIN"))).orElseThrow().changes().toString()).toList();
    }
}
