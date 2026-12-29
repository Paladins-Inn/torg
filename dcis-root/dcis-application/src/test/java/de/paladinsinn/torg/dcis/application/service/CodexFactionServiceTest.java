/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.UnknownCosmException;
import de.paladinsinn.torg.dcis.application.port.out.CosmPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.DcisEvent;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.domain.model.CodexFaction;
import de.paladinsinn.torg.dcis.domain.model.Cosm;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionNamingPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The DCIS takes over the factions of the Torg Codex (ADR-003, ADR-043). All data is synthetic. */
class CodexFactionServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID ID = new UUID(1, 1);
    private static final Cosm UNKNOWN = new Cosm(new UUID(2, 1), "unknown", "Unknown", null, null);
    private static final Cosm AYSLE = new Cosm(new UUID(2, 2), "aysle", "Aysle", null, null);

    private final FactionPersistencePort persistence = mock(FactionPersistencePort.class);
    private final CosmPersistencePort cosms = mock(CosmPersistencePort.class);
    private final Map<UUID, Faction> stored = new HashMap<>();
    private final List<DcisEvent> events = new ArrayList<>();
    private int saves;
    private long operatives;
    private final CodexFactionService service = new CodexFactionService(persistence, cosms, new FactionNamingPolicy(),
            events::add, CLOCK);

    @BeforeEach
    void setUp() {
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(stored.get(call.<UUID>getArgument(0))));
        when(persistence.slugExists(anyString())).thenAnswer(call -> stored.values().stream()
                .anyMatch(faction -> faction.getSlug().equals(call.getArgument(0))));
        when(persistence.countActiveOperatives(anyString())).thenAnswer(call -> operatives);
        when(persistence.save(any())).thenAnswer(call -> {
            saves++;
            Faction faction = call.getArgument(0);
            stored.put(faction.getId(), faction);
            return faction;
        });
        when(cosms.findBySlug("unknown")).thenReturn(Optional.of(UNKNOWN));
        when(cosms.findBySlug("aysle")).thenReturn(Optional.of(AYSLE));
    }

    private static CodexFaction free(final long revision, final String name) {
        return new CodexFaction(ID, revision, false, false, "syn", name, "aysle", "SYN system", "SYN text");
    }

    private static CodexFaction restricted(final long revision) {
        return new CodexFaction(ID, revision, false, true, "syn", "SYN", null, null, null);
    }

    private static CodexFaction deleted(final long revision) {
        return new CodexFaction(ID, revision, true, false, "syn", "SYN", "aysle", "SYN system", "SYN text");
    }

    private FactionEvent event() {
        assertThat(events).hasSize(1);
        FactionEvent event = (FactionEvent) events.removeFirst();
        assertThat(event.history().actor()).as("no author").isNull();
        return event;
    }

    private String entry(final FactionEvent event) {
        return event.history().entries().stream().map(EventHistoryEntry::textKey).findFirst().orElseThrow();
    }

    @Test
    void aNewFactionIsCreatedWithTheIdOfTheTorgCodex() {
        Faction faction = service.takeOver(free(3, "SYN")).orElseThrow();

        assertThat(faction.getId()).isEqualTo(ID);
        assertThat(faction.getCosm()).isEqualTo("aysle");
        assertThat(faction.getCosmId()).isEqualTo(AYSLE.id());
        assertThat(faction.getSystemName()).isEqualTo("SYN system");
        assertThat(faction.getDescription()).isEqualTo("SYN text");
        assertThat(faction.getCodexRevision()).isEqualTo(3);
        FactionEvent event = event();
        assertThat(event.change()).isEqualTo(DcisChange.CREATED);
        assertThat(entry(event)).isEqualTo("history.default.created");
    }

    @Test
    void aNewRestrictedFactionHasTheCosmUnknownUntilTheTorgCodexPublishesIt() {
        Faction hidden = service.takeOver(restricted(1)).orElseThrow();

        assertThat(hidden.getCosm()).isEqualTo("unknown");
        assertThat(hidden.getDescription()).isNull();
        assertThat(hidden.getSystemName()).isNull();
        assertThat(service.takeOver(free(2, "SYN")).orElseThrow().getCosm()).isEqualTo("aysle");
        assertThat(service.takeOver(new CodexFaction(ID, 3, false, false, "syn", "SYN", "tharkold", null, null))
                .orElseThrow().getCosm()).as("a known cosm never changes").isEqualTo("aysle");
    }

    @Test
    void anOlderRevisionIsIgnoredAndTheSameOneChangesOnlyWhatDiffers() {
        service.takeOver(free(5, "SYN"));
        events.clear();

        assertThat(service.takeOver(free(4, "Older"))).isEmpty();
        assertThat(stored.get(ID).getName()).isEqualTo("SYN");
        int before = saves;
        assertThat(service.takeOver(free(5, "SYN"))).contains(stored.get(ID));
        assertThat(saves).as("the same state").isEqualTo(before);
        assertThat(service.takeOver(free(6, "SYN"))).isPresent();
        assertThat(stored.get(ID).getCodexRevision()).isEqualTo(6);
        assertThat(events).as("only the revision grew").isEmpty();

        // somebody changed the faction through the deprecated API: the event of the same revision overwrites it
        stored.put(ID, stored.get(ID).toBuilder().name("Local").build());
        assertThat(service.takeOver(free(6, "SYN")).orElseThrow().getName()).isEqualTo("SYN");
        FactionEvent event = event();
        assertThat(event.change()).isEqualTo(DcisChange.UPDATED);
        assertThat(entry(event)).isEqualTo("history.default.modified");
    }

    @Test
    void everyFieldOfTheStateCounts() {
        Faction state = service.takeOver(free(1, "SYN")).orElseThrow();
        for (Faction local : List.of(state.toBuilder().description("Local").build(),
                state.toBuilder().systemName("Local").build(), state.toBuilder().cosm("unknown").build())) {
            stored.put(ID, local);
            events.clear();

            service.takeOver(free(1, "SYN"));

            assertThat(events).hasSize(1);
        }
    }

    @Test
    void aSlugOfAnotherFactionAndInvalidDataAreRefused() {
        stored.put(new UUID(9, 9), Faction.newFor("syn", "Other", null, "aysle", AYSLE.id(), null, CLOCK));

        assertThat(service.takeOver(free(1, "SYN"))).isEmpty();
        stored.clear();
        assertThat(service.takeOver(free(1, " "))).isEmpty();
        assertThat(stored).isEmpty();
        assertThat(events).isEmpty();
    }

    @Test
    void anUnknownCosmIsTriedAgainLater() {
        CodexFaction early = new CodexFaction(ID, 1, false, false, "syn", "SYN", "syn-cosm", null, null);

        assertThatThrownBy(() -> service.takeOver(early)).isInstanceOf(UnknownCosmException.class)
                .hasMessageContaining("syn-cosm");
        assertThat(stored).isEmpty();
    }

    @Test
    void aDeletedFactionWithActiveOperativesIsOnlyWithdrawn() {
        service.takeOver(free(1, "SYN"));
        events.clear();
        operatives = 2;

        assertThat(service.takeOver(deleted(2))).as("no images follow").isEmpty();

        assertThat(stored.get(ID)).satisfies(faction -> {
            assertThat(faction.isDeleted()).isFalse();
            assertThat(faction.isWithdrawn()).isTrue();
            assertThat(faction.getDescription()).isEqualTo("SYN text");
        });
        FactionEvent event = event();
        assertThat(event.change()).isEqualTo(DcisChange.UPDATED);
        assertThat(entry(event)).isEqualTo("history.faction.withdrawn");
        service.takeOver(deleted(2));
        assertThat(events).as("a repeated event").isEmpty();

        // the last operative is gone, and the event is sent again
        operatives = 0;
        service.takeOver(deleted(2));
        assertThat(stored.get(ID).isDeleted()).isTrue();
        assertThat(stored.get(ID).isWithdrawn()).isFalse();
        assertThat(entry(event())).isEqualTo("history.default.deleted");
    }

    @Test
    void aFactionWithoutOperativesIsDeletedAndCanComeBack() {
        service.takeOver(free(1, "SYN"));
        events.clear();

        service.takeOver(deleted(2));
        assertThat(stored.get(ID).isDeleted()).isTrue();
        assertThat(event().change()).isEqualTo(DcisChange.DELETED);
        service.takeOver(deleted(2));
        assertThat(events).isEmpty();
        service.takeOver(new CodexFaction(ID, 2, true, true, "syn", "SYN last name", null, null, null));
        assertThat(entry(event())).as("the last state of a deleted faction").isEqualTo("history.default.modified");
        // a change that comes after the deletion with an old revision does not revive it
        assertThat(service.takeOver(free(1, "SYN"))).isEmpty();
        assertThat(stored.get(ID).isDeleted()).isTrue();

        assertThat(service.takeOver(free(3, "SYN")).orElseThrow().isDeleted()).isFalse();
        FactionEvent event = event();
        assertThat(event.change()).isEqualTo(DcisChange.UPDATED);
        assertThat(entry(event)).isEqualTo("history.default.restored");
    }

    @Test
    void aDeletionBeforeTheCreationLeavesADeletedFaction() {
        assertThat(service.takeOver(deleted(2))).isEmpty();

        assertThat(stored.get(ID).isDeleted()).isTrue();
        assertThat(event().change()).isEqualTo(DcisChange.DELETED);
        assertThat(service.takeOver(free(1, "SYN"))).isEmpty();
        assertThat(stored.get(ID).isDeleted()).isTrue();
    }

    /** Free, bound, and free again (ADR-043): the DCIS shows the text of the Torg Codex only while the Torg Codex does. */
    @Test
    void theTextOfAFreeFactionDisappearsWhileItIsBound() {
        service.takeOver(free(1, "SYN"));
        events.clear();

        Faction bound = service.takeOver(restricted(2)).orElseThrow();

        assertThat(bound.getDescription()).isNull();
        assertThat(bound.getSystemName()).isNull();
        assertThat(bound.getCosm()).isEqualTo("unknown");
        assertThat(entry(event())).isEqualTo("history.default.modified");
        assertThat(HistoryOwner.of(bound).withheld()).containsExactlyInAnyOrder("cosm", "systemName", "description");

        Faction again = service.takeOver(free(3, "SYN")).orElseThrow();

        assertThat(again.getDescription()).isEqualTo("SYN text");
        assertThat(again.getCosm()).isEqualTo("aysle");
        assertThat(HistoryOwner.of(again).withheld()).isEmpty();
    }

    /** The factions of the open data whose texts the Torg Codex never sent, for example those of Aysle. */
    @Test
    void aBoundFactionKeepsTheTextOfTheDcis() {
        stored.put(ID, Faction.newFor("syn", "SYN", "Own text", "aysle", AYSLE.id(), "Own system", CLOCK).toBuilder().id(ID)
                .build());

        Faction bound = service.takeOver(restricted(1)).orElseThrow();

        assertThat(bound.getDescription()).isEqualTo("Own text");
        assertThat(bound.getSystemName()).isEqualTo("Own system");
        assertThat(bound.getCosm()).isEqualTo("aysle");
        assertThat(HistoryOwner.of(bound).withheld()).isEmpty();
    }
}
