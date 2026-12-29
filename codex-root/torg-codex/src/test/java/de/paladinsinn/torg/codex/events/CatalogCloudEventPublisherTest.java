/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import de.paladinsinn.torg.codex.application.port.in.CatalogEntryRepeated;
import de.paladinsinn.torg.codex.application.port.in.CatalogSnapshotQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogSnapshotQuery.Snapshot;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntryDeleted;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntrySaved;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.PublicCosm;
import de.paladinsinn.torg.codex.domain.access.PublicFaction;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Faction;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The mapping of the changes of factions and cosms to the events of the event catalogue (ADR-003, ADR-019). */
class CatalogCloudEventPublisherTest {
    private static final UUID EDITOR = new UUID(9, 9);
    private static final UUID LOGO = UUID.fromString("5e000000-0013-4000-8000-000000000001");
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 29, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Faction FREE = faction("5e000000-0012-4000-8000-000000000001", "core-rulebook", null);
    private static final Faction BOUND = faction("5e000000-0012-4000-8000-000000000002", "sourcebook-aysle", LOGO);
    private static final PublicCosm COSM = new PublicCosm(new UUID(2, 1), "syn-cosm", "SYN Cosm");

    private final List<Object> published = new ArrayList<>();
    private final CatalogSnapshotQuery snapshots = mock(CatalogSnapshotQuery.class);

    private static Faction faction(final String id, final String product, final UUID logo) {
        return new Faction(UUID.fromString(id), "syn-faction", "SYN Faction", null, Set.of(product), "syn-cosm",
                "SYN TEXT archive", "SYN TEXT description", logo, null, null);
    }

    private static Optional<PublicFaction> state(final Faction faction) {
        return PublicFaction.of(faction, new CatalogAccessPolicy());
    }

    @BeforeEach
    void setUp() {
        when(snapshots.findFaction(any())).thenReturn(Optional.empty());
        when(snapshots.findCosm(any())).thenReturn(Optional.empty());
        for (Faction faction : List.of(FREE, BOUND)) {
            when(snapshots.findFaction(faction.id())).thenReturn(state(faction).map(found -> new Snapshot<>(found, 3)));
        }
        when(snapshots.lastStateOf(any())).thenAnswer(call -> state(call.getArgument(0)));
        when(snapshots.findCosm(COSM.id())).thenReturn(Optional.of(new Snapshot<>(COSM, 4)));
    }

    private void send(final String baseUrl, final Object payload) {
        new CatalogCloudEventPublisher(snapshots, new CatalogEventProperties(baseUrl), published::add,
                Clock.fixed(Instant.from(NOW), ZoneOffset.UTC)).on(new DomainEvent<>("test", payload));
    }

    @Test
    void aFreeFactionIsSentWithItsPublicState() {
        send("https://codex.example/", new EditorialEntrySaved("factions", FREE.id(), true, EDITOR));

        assertThat(published).singleElement().isInstanceOf(FactionCreatedV1.class);
        assertThat(JSON.writeValueAsString(published.getFirst())).isEqualTo("{\"id\":\"" + FREE.id()
                + "\",\"revision\":3,\"deleted\":null,\"slug\":\"syn-faction\",\"name\":\"SYN Faction\",\"restricted\":false,"
                + "\"cosm\":\"syn-cosm\",\"systemName\":\"SYN TEXT archive\",\"description\":\"SYN TEXT description\","
                + "\"publications\":[\"core-rulebook\"],\"logoUrl\":null,\"faviconUrl\":null,\"iconUrl\":null}");
    }

    @Test
    void aBoundFactionIsSentWithoutItsTextsAndWithItsImages() {
        send("https://codex.example/", new EditorialEntrySaved("factions", BOUND.id(), false, EDITOR));
        send("https://codex.example", new EditorialEntryDeleted("factions", BOUND, 4, EDITOR));

        var data = new FactionData(BOUND.id(), 3, null, "syn-faction", "SYN Faction", true, null, null, null,
                List.of("sourcebook-aysle"), "https://codex.example/images/" + LOGO, null, null);
        assertThat(published).containsExactly(new FactionUpdatedV1(data), new FactionDeletedV1(new FactionData(BOUND.id(),
                4, NOW, "syn-faction", "SYN Faction", true, null, null, null, List.of("sourcebook-aysle"),
                "https://codex.example/images/" + LOGO, null, null)));
        assertThat(published).allSatisfy(event -> assertThat(JSON.writeValueAsString(event)).doesNotContain("SYN TEXT"));
    }

    @Test
    void aCosmIsSentWithItsIdentifiersAndNameOnly() {
        send(null, new EditorialEntrySaved("cosms", COSM.id(), true, EDITOR));
        send(null, new EditorialEntrySaved("cosms", COSM.id(), false, EDITOR));
        send(null, new CatalogEntryRepeated("cosms", COSM.id()));

        var data = new CosmData(COSM.id(), 4, "syn-cosm", "SYN Cosm");
        assertThat(published).containsExactly(new CosmCreatedV1(data), new CosmUpdatedV1(data), new CosmUpdatedV1(data));
        assertThat(JSON.writeValueAsString(published.getFirst())).isEqualTo("{\"id\":\"" + COSM.id()
                + "\",\"revision\":4,\"slug\":\"syn-cosm\",\"name\":\"SYN Cosm\"}");
    }

    @Test
    void aRepeatedFactionIsSentAsUpdated() {
        send(null, new CatalogEntryRepeated("factions", FREE.id()));

        assertThat(published).singleElement().isInstanceOf(FactionUpdatedV1.class);
    }

    @Test
    void withoutThePublicAddressAFactionWithImagesIsNotSent() {
        send(" ", new EditorialEntrySaved("factions", BOUND.id(), false, EDITOR));
        send("", new EditorialEntrySaved("factions", icon(), false, EDITOR));

        assertThat(published).isEmpty();
    }

    /** A faction with a favicon and one with an icon count as illustrated, too. */
    private UUID icon() {
        for (boolean favicon : new boolean[] {true, false}) {
            when(snapshots.findFaction(FREE.id())).thenReturn(Optional.of(new Snapshot<>(new PublicFaction(FREE.id(),
                    "syn-faction", "SYN Faction", false, null, null, null, List.of(), null, favicon ? LOGO : null,
                    favicon ? null : LOGO), 1)));
            send("", new CatalogEntryRepeated("factions", FREE.id()));
        }
        return FREE.id();
    }

    @Test
    void otherEventsAndHiddenEntriesSendNothing() {
        send(null, "payload");
        send(null, new EditorialEntrySaved("spells", FREE.id(), true, EDITOR));
        send(null, new EditorialEntrySaved("factions", EDITOR, true, EDITOR));
        send(null, new EditorialEntrySaved("cosms", EDITOR, true, EDITOR));
        send(null, new EditorialEntryDeleted("spells", mock(CatalogEntry.class), 1, EDITOR));

        assertThat(published).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"faction, created", "faction, updated", "faction, deleted", "cosm, created", "cosm, updated",
            "cosm, deleted"})
    void everyEventHasTheNamesOfTheCatalogueAndCanBeReadAgain(final String area, final String change) throws Exception {
        Class<?> type = Class.forName(FactionData.class.getPackageName() + "." + capital(area) + capital(change) + "V1");
        Object data = "cosm".equals(area) ? new CosmData(COSM.id(), 1, "syn", "SYN")
                : new FactionData(COSM.id(), 1, NOW, "syn", "SYN", false, "c", "s", "d", List.of("p"), null, null, null);
        Object event = type.getDeclaredConstructors()[0].newInstance(data);

        assertThat(type.getAnnotation(CloudEventType.class)).returns("torg-codex." + area + "." + change,
                CloudEventType::routingKey).returns("de.paladinsinn.torg.codex." + area + "." + change + ".v1",
                CloudEventType::value);
        assertThat(((CloudEventSubject) event).cloudEventSubject()).isEqualTo(COSM.id().toString());
        assertThat((Object) JSON.readValue(JSON.writeValueAsString(event), type)).isEqualTo(event);
    }

    private static String capital(final String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }
}
