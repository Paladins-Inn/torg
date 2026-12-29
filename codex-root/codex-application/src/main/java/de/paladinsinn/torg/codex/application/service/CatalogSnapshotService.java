/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogSnapshotQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialDetail;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialSummary;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.PublicCosm;
import de.paladinsinn.torg.codex.domain.access.PublicFaction;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Faction;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Reads the public state of the factions and the cosms (ADR-003, ADR-019). The queries that it gets see the complete
 * entries; every answer passes {@link PublicFaction} or {@link PublicCosm}, which remove what an anonymous reader does
 * not see.
 */
@RequiredArgsConstructor
public class CatalogSnapshotService implements CatalogSnapshotQuery {
    private static final int PAGE = 100;
    @NonNull
    private final RestrictedCatalogQuery<Faction> factions;
    @NonNull
    private final RestrictedCatalogQuery<Cosm> cosms;
    @NonNull
    private final EditorialCatalogWritePort revisions;
    @NonNull
    private final CatalogAccessPolicy policy;

    @Override
    public Optional<Snapshot<PublicFaction>> findFaction(final UUID id) {
        return factions.editorialDetail(id).map(EditorialDetail::source).flatMap(this::lastStateOf)
                .flatMap(state -> snapshot(CatalogArea.FACTION, id, state));
    }

    @Override
    public Optional<Snapshot<PublicCosm>> findCosm(final UUID id) {
        return cosms.editorialDetail(id).map(EditorialDetail::source).flatMap(cosm -> PublicCosm.of(cosm, policy))
                .flatMap(state -> snapshot(CatalogArea.COSM, id, state));
    }

    @Override
    public Optional<PublicFaction> lastStateOf(final Faction faction) {
        return PublicFaction.of(faction, policy);
    }

    @Override
    public List<UUID> factionIds() {
        return ids(offset -> factions.editorialSearch(null, offset, PAGE));
    }

    @Override
    public List<UUID> cosmIds() {
        return ids(offset -> cosms.editorialSearch(null, offset, PAGE));
    }

    private <T> Optional<Snapshot<T>> snapshot(final CatalogArea area, final UUID id, final T state) {
        return revisions.revision(area, id).stream().mapToObj(revision -> new Snapshot<>(state, revision)).findFirst();
    }

    private static List<UUID> ids(final Function<Integer, RestrictedCatalogQuery.EditorialPage> search) {
        List<UUID> ids = new ArrayList<>();
        Integer offset = 0;
        while (offset != null) {
            var page = search.apply(offset);
            page.items().stream().map(EditorialSummary::id).forEach(ids::add);
            offset = page.nextOffset();
        }
        return ids;
    }
}
