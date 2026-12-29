/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.CosmPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Cosm;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * The reference lists of the DCIS: the factions (tenants) from the table {@code dcis_faction} and the cosms from the table
 * {@code dcis_cosm}, both led by the Torg Codex (ADR-043). A deleted faction is no longer known; a withdrawn faction and a
 * deleted cosm stay readable, but nobody can choose them.
 */
@RequiredArgsConstructor
public class PersistedCatalogReferenceAdapter implements CatalogReferencePort {
    @NonNull
    private final FactionPersistencePort factions;
    @NonNull
    private final CosmPersistencePort cosms;

    @Override
    public List<String> factions() {
        return factions.findAllActive().stream().map(Faction::getSlug).toList();
    }

    @Override
    public List<String> withdrawnFactions() {
        return factions.findAllActive().stream().filter(Faction::isWithdrawn).map(Faction::getSlug).toList();
    }

    @Override
    public boolean isWithdrawnFaction(final String slug) {
        return slug != null && factions.findBySlug(slug)
                .filter(faction -> !faction.isDeleted() && faction.isWithdrawn()).isPresent();
    }

    @Override
    public Map<String, String> factionNames() {
        Map<String, String> names = new LinkedHashMap<>();
        factions.findAllActive().forEach(faction -> names.put(faction.getSlug(), faction.getName()));
        return Collections.unmodifiableMap(names);
    }

    @Override
    public Map<String, UUID> cosmIds() {
        Map<String, UUID> ids = new LinkedHashMap<>();
        selectableCosms().forEach(cosm -> ids.put(cosm.slug(), cosm.id()));
        return Collections.unmodifiableMap(ids);
    }

    @Override
    public Map<String, String> cosmNames() {
        Map<String, String> names = new LinkedHashMap<>();
        cosms.findAll().forEach(cosm -> names.put(cosm.slug(), cosm.name()));
        return Collections.unmodifiableMap(names);
    }

    @Override
    public List<String> cosms() {
        return selectableCosms().map(Cosm::slug).toList();
    }

    @Override
    public boolean isKnownCosm(final String slug) {
        return slug != null && cosms.findBySlug(slug).filter(cosm -> !cosm.isDeleted()).isPresent();
    }

    /**
     * Looks the one slug up instead of loading every faction.
     *
     * @param slug the faction slug.
     * @return {@code true} if a faction with the slug exists and is not deleted.
     */
    @Override
    public boolean isKnownFaction(final String slug) {
        return slug != null && factions.findBySlug(slug).filter(faction -> !faction.isDeleted()).isPresent();
    }

    /** The default cosm first, then the others by their name. */
    private Stream<Cosm> selectableCosms() {
        return cosms.findAll().stream().filter(cosm -> !cosm.isDeleted())
                .sorted(Comparator.comparing(cosm -> !Faction.DEFAULT_COSM.equals(cosm.slug())));
    }
}
