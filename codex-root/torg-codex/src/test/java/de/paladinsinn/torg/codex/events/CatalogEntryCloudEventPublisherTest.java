/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import de.paladinsinn.torg.codex.application.port.in.CatalogEntryRepeated;
import de.paladinsinn.torg.codex.application.port.in.CatalogEntrySnapshotQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogEntrySnapshotQuery.Snapshot;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntriesRelated;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntryDeleted;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntrySaved;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.PublicEntry;
import de.paladinsinn.torg.codex.domain.access.PublicSpell;
import de.paladinsinn.torg.codex.domain.access.PublicTeaser;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The mapping of the changes of the catalog entries besides factions and cosms to the events of the event catalogue
 * (ADR-003, ADR-019): only an anonymous reader's view, a time to live, the area header, and the teaser of a locked entry.
 */
class CatalogEntryCloudEventPublisherTest {
    private static final UUID EDITOR = new UUID(9, 9);
    private static final UUID ID = new UUID(5, 1);
    private static final String BOOK = "sourcebook-syn";
    private static final String GATED = "Open. <IF:" + BOOK + ">SECRET passage</IF>";
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 31, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final Duration TTL = Duration.ofHours(3);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final List<String> CHANGES = List.of("created", "updated", "deleted");

    private final List<Object> published = new ArrayList<>();
    private final CatalogEntrySnapshotQuery snapshots = mock(CatalogEntrySnapshotQuery.class);
    private PublicSpell open;
    private PublicTeaser teaser;

    private static Spell spell(final Set<String> products) {
        return new Spell(ID, "SYN Spell", null, products, null, null, null, null, null, null, GATED, null);
    }

    @BeforeEach
    void setUp() {
        open = PublicSpell.of(spell(Set.of("core-rulebook", BOOK)), new CatalogAccessPolicy()).orElseThrow();
        teaser = new PublicTeaser(ID, "SYN Spell", "spell", List.of(new PublicTeaser.Product(BOOK, "SYN Book",
                "https://www.drivethrurpg.com/product/4711")));
        when(snapshots.areas()).thenReturn(List.of(CatalogArea.PUBLICATION, CatalogArea.SPELL, CatalogArea.COSM));
        when(snapshots.find(any(), any())).thenReturn(Optional.empty());
        when(snapshots.find(CatalogArea.SPELL, ID)).thenReturn(Optional.of(new Snapshot(open, 3)));
        when(snapshots.teaserOf(any(), any())).thenReturn(Optional.empty());
        when(snapshots.lastStateOf(any())).thenReturn(Optional.empty());
    }

    private void send(final Object payload) {
        new CatalogEntryCloudEventPublisher(snapshots, new CatalogEventProperties("", TTL), published::add,
                Clock.fixed(Instant.from(NOW), ZoneOffset.UTC)).on(new DomainEvent<>("test", payload));
    }

    @Test
    void aSavedEntryIsSentAsAnAnonymousReaderSeesIt() {
        send(new EditorialEntrySaved("spells", ID, true, EDITOR));
        send(new EditorialEntrySaved("spells", ID, false, EDITOR));
        send(new CatalogEntryRepeated("spells", ID));
        send(new EditorialEntriesRelated(List.of(new EditorialEntriesRelated.Entry("spells", ID),
                new EditorialEntriesRelated.Entry("factions", ID)), EDITOR));

        assertThat(published).containsExactly(new SpellCreatedV1(3, null, open, TTL), new SpellUpdatedV1(3, null, open,
                TTL), new SpellUpdatedV1(3, null, open, TTL), new SpellUpdatedV1(3, null, open, TTL));
        String json = JSON.writeValueAsString(published.getFirst());
        assertThat(json).startsWith("{\"revision\":3,\"deleted\":null,\"id\":\"" + ID + "\",\"slug\":\"syn-spell\"")
                .doesNotContain("SECRET").doesNotContain("timeToLive");
        assertThat(new ConditionalBlockProcessor().process(GATED, Set.of("core-rulebook", BOOK)))
                .as("the owner of the publication reads what the event leaves out").contains("SECRET passage");
    }

    @Test
    void aNewLockedEntryAlsoSendsItsTeaser() {
        when(snapshots.teaserOf(CatalogArea.SPELL, ID)).thenReturn(Optional.of(teaser));

        send(new EditorialEntrySaved("spells", ID, true, EDITOR));
        send(new EditorialEntrySaved("spells", ID, false, EDITOR));

        assertThat(published).containsExactly(new SpellCreatedV1(3, null, open, TTL), new TeaserCreatedV1(teaser, TTL),
                new SpellUpdatedV1(3, null, open, TTL));
        var event = (TeaserCreatedV1) published.get(1);
        assertThat(event.cloudEventSubject()).isEqualTo(ID.toString());
        assertThat(event.messageHeaders()).containsExactly(Map.entry("ce-catalogarea", "spell"));
        assertThat(event.timeToLive()).isEqualTo(TTL);
        assertThat(JSON.writeValueAsString(event)).isEqualTo("{\"entry\":\"" + ID + "\",\"name\":\"SYN Spell\","
                + "\"category\":\"spell\",\"publications\":[{\"codexId\":\"" + BOOK + "\",\"name\":\"SYN Book\","
                + "\"productUrl\":\"https://www.drivethrurpg.com/product/4711\"}]}");
        assertThat((Object) JSON.readValue(JSON.writeValueAsString(event), TeaserCreatedV1.class))
                .isEqualTo(new TeaserCreatedV1(teaser, null));
        assertThat(TeaserCreatedV1.class.getAnnotation(CloudEventType.class))
                .returns("torg-codex.teaser.created", CloudEventType::routingKey)
                .returns("de.paladinsinn.torg.codex.teaser.created.v1", CloudEventType::value);
    }

    @Test
    void aDeletedEntryIsSentWithItsLastPublicState() {
        when(snapshots.lastStateOf(any())).thenReturn(Optional.of(open));

        send(new EditorialEntryDeleted("spells", spell(Set.of(BOOK)), 4, EDITOR));

        assertThat(published).containsExactly(new SpellDeletedV1(4, NOW, open, TTL));
    }

    @Test
    void otherEventsForeignAreasAndHiddenEntriesSendNothing() {
        when(snapshots.lastStateOf(any())).thenReturn(Optional.of(open));
        send("payload");
        send(new EditorialEntrySaved("factions", ID, true, EDITOR));
        send(new EditorialEntrySaved("unknown", ID, true, EDITOR));
        send(new EditorialEntrySaved("spells", EDITOR, true, EDITOR));
        send(new CatalogEntryRepeated("cosms", ID));
        send(new EditorialEntryDeleted("factions", spell(Set.of(BOOK)), 4, EDITOR));
        send(new EditorialEntryDeleted("cosms", spell(Set.of(BOOK)), 4, EDITOR));
        when(snapshots.lastStateOf(any())).thenReturn(Optional.empty());
        send(new EditorialEntryDeleted("spells", spell(Set.of()), 4, EDITOR));

        assertThat(published).isEmpty();
    }

    static Stream<Arguments> events() {
        return Arrays.stream(CatalogArea.values()).filter(area -> CatalogEntryEvents.of(area).isPresent())
                .flatMap(area -> CHANGES.stream().map(change -> Arguments.of(area, change)));
    }

    @ParameterizedTest
    @MethodSource("events")
    void everyEventHasTheNamesOfTheCatalogueAndCanBeReadAgain(final CatalogArea area, final String change)
            throws Exception {
        Class<?> type = Class.forName(SpellCreatedV1.class.getPackageName() + "." + className(area.eventName())
                + capital(change) + "V1");
        PublicEntry data = sample(type.getRecordComponents()[2].getType());
        var factories = CatalogEntryEvents.of(area).orElseThrow();
        var factory = switch (change) {
            case "created" -> factories.created();
            case "updated" -> factories.updated();
            default -> factories.deleted();
        };
        CatalogEntryEvent event = factory.create(2, NOW, data, TTL);

        assertThat(event).isInstanceOf(type);
        assertThat(type.getAnnotation(CloudEventType.class)).returns("torg-codex." + area.eventName() + "." + change,
                CloudEventType::routingKey).returns("de.paladinsinn.torg.codex." + area.eventName() + "." + change
                + ".v1", CloudEventType::value);
        assertThat(event.cloudEventSubject()).isEqualTo(ID.toString());
        assertThat(event.timeToLive()).isEqualTo(TTL);
        assertThat(event.messageHeaders()).containsExactly(Map.entry("ce-catalogarea", area.eventName()));
        assertThat(event.revision()).isEqualTo(2);
        assertThat(event.deleted()).isEqualTo(NOW);
        assertThat(event.data()).isEqualTo(data);
        String json = JSON.writeValueAsString(event);
        assertThat(json).contains("\"id\":\"" + ID + "\"").doesNotContain("timeToLive").doesNotContain("\"data\"");
        assertThat((Object) JSON.readValue(json, type)).isEqualTo(factory.create(2, NOW, data, null));
    }

    @Test
    void theFactionAndCosmEventsCarryTheAreaHeader() {
        var cosm = new CosmCreatedV1(new CosmData(ID, 1, "syn", "SYN"));
        var faction = new FactionDeletedV1(new FactionData(ID, 1, NOW, "syn", "SYN", true, null, null, null, List.of(),
                null, null, null));

        assertThat(cosm.messageHeaders()).containsExactly(Map.entry("ce-catalogarea", "cosm"));
        assertThat(faction.messageHeaders()).containsExactly(Map.entry("ce-catalogarea", "faction"));
        assertThat(JSON.writeValueAsString(cosm)).doesNotContain("catalogarea");
        assertThat(CatalogEntryEvents.of(CatalogArea.FACTION)).isEmpty();
    }

    @Test
    void theTimeToLiveDefaultsToADay() {
        assertThat(new CatalogEventProperties("https://codex.example/").ttl()).isEqualTo(Duration.ofHours(24));
        assertThat(new CatalogEventProperties(null, Duration.ZERO).ttl()).isEqualTo(Duration.ofHours(24));
        assertThat(new CatalogEventProperties(null, Duration.ofSeconds(-1)).ttl()).isEqualTo(Duration.ofHours(24));
        assertThat(new CatalogEventProperties(null, TTL).ttl()).isEqualTo(TTL);
    }

    private static PublicEntry sample(final Class<?> type) throws Exception {
        RecordComponent[] components = type.getRecordComponents();
        Object[] values = new Object[components.length];
        for (int i = 0; i < components.length; i++) {
            values[i] = value(components[i].getType());
        }
        Constructor<?> constructor = type.getDeclaredConstructor(Arrays.stream(components)
                .map(RecordComponent::getType).toArray(Class<?>[]::new));
        return (PublicEntry) constructor.newInstance(values);
    }

    private static Object value(final Class<?> type) {
        if (type == UUID.class) {
            return ID;
        }
        if (type == String.class) {
            return "syn";
        }
        if (type == boolean.class) {
            return Boolean.TRUE;
        }
        if (type == int.class) {
            return 3;
        }
        if (type == List.class) {
            return List.of();
        }
        if (type == SortedMap.class) {
            return new TreeMap<>();
        }
        return null;
    }

    private static String className(final String eventName) {
        StringBuilder name = new StringBuilder();
        for (String word : eventName.split("-")) {
            name.append(capital(word));
        }
        return name.toString();
    }

    private static String capital(final String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }
}
