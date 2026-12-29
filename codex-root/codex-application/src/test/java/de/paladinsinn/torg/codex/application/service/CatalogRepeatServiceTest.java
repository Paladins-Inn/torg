/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogEntryRepeated;
import de.paladinsinn.torg.codex.application.port.in.CatalogRepeated;
import de.paladinsinn.torg.codex.application.port.in.CatalogSnapshotQuery.Snapshot;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialDetail;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialPage;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialSummary;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.PublicCosm;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Faction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The public state of the factions and cosms for other systems, and its repetition (ADR-003, ADR-019, ADR-025). */
class CatalogRepeatServiceTest {
    private static final UUID CALLER = new UUID(1, 1);
    private static final Faction FREE = faction(2, "core-rulebook");
    private static final Faction BOUND = faction(3, "sourcebook-aysle");
    private static final Cosm COSM = new Cosm(new UUID(1, 4), "syn-cosm", "SYN Cosm", null, Set.of("core-rulebook"),
            Map.of(), "text", "laws");

    private final List<DomainEvent<?>> events = new ArrayList<>();
    private Optional<UUID> caller = Optional.of(CALLER);
    private CatalogSnapshotService snapshots;
    private CatalogRepeatService service;

    private static Faction faction(final long id, final String product) {
        return new Faction(new UUID(1, id), "syn-" + id, "SYN " + id, null, Set.of(product), "syn-cosm", null, "text",
                null, null, null);
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        RestrictedCatalogQuery<Faction> factions = mock(RestrictedCatalogQuery.class);
        when(factions.editorialSearch(any(), eq(0), anyInt())).thenReturn(page(100, FREE.id()));
        when(factions.editorialSearch(any(), eq(100), anyInt())).thenReturn(page(null, BOUND.id()));
        when(factions.editorialDetail(FREE.id())).thenReturn(Optional.of(new EditorialDetail<>(FREE)));
        when(factions.editorialDetail(BOUND.id())).thenReturn(Optional.of(new EditorialDetail<>(BOUND)));
        RestrictedCatalogQuery<Cosm> cosms = mock(RestrictedCatalogQuery.class);
        when(cosms.editorialSearch(any(), eq(0), anyInt())).thenReturn(page(null, COSM.id()));
        when(cosms.editorialDetail(COSM.id())).thenReturn(Optional.of(new EditorialDetail<>(COSM)));
        EditorialCatalogWritePort writer = mock(EditorialCatalogWritePort.class);
        when(writer.revision(any(), any())).thenReturn(OptionalLong.empty());
        when(writer.revision(CatalogArea.FACTION, FREE.id())).thenReturn(OptionalLong.of(4));
        when(writer.revision(CatalogArea.COSM, COSM.id())).thenReturn(OptionalLong.of(5));
        snapshots = new CatalogSnapshotService(factions, cosms, writer, new CatalogAccessPolicy());
        service = new CatalogRepeatService(snapshots, () -> caller, events::add);
    }

    private static EditorialPage page(final Integer next, final UUID id) {
        return new EditorialPage(List.of(new EditorialSummary(id, "SYN")), next);
    }

    @Test
    void everyFactionAndCosmIsRepeatedOnce() {
        assertThat(service.repeatAll()).isEqualTo(3);

        assertThat(events).extracting(event -> (Object) event.payload()).containsExactly(
                new CatalogEntryRepeated("cosms", COSM.id()), new CatalogEntryRepeated("factions", FREE.id()),
                new CatalogEntryRepeated("factions", BOUND.id()), new CatalogRepeated(3, CALLER));
        assertThat(events).extracting(DomainEvent::type).containsOnly(CatalogEntryRepeated.TYPE, CatalogRepeated.TYPE);
    }

    @Test
    void anybodyElseIsRefusedAndNothingIsSent() {
        caller = Optional.empty();

        assertThat(catchThrowableOfType(EditorialCatalogException.class, service::repeatAll).reason())
                .isEqualTo(EditorialCatalogException.Reason.DENIED);
        assertThat(events).isEmpty();
    }

    @Test
    void aSnapshotCarriesThePublicStateAndTheRevision() {
        assertThat(snapshots.findFaction(FREE.id())).get().returns(4L, Snapshot::revision)
                .satisfies(found -> assertThat(found.state().description()).isEqualTo("text"));
        assertThat(snapshots.findFaction(BOUND.id())).as("without a revision, the entry is gone").isEmpty();
        assertThat(snapshots.findFaction(CALLER)).isEmpty();
        assertThat(snapshots.findCosm(COSM.id()))
                .contains(new Snapshot<>(new PublicCosm(COSM.id(), "syn-cosm", "SYN Cosm"), 5));
        assertThat(snapshots.lastStateOf(BOUND)).get()
                .satisfies(state -> assertThat(state.description()).isNull());
    }
}
