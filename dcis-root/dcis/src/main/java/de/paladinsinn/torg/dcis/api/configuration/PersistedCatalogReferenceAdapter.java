/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Faction;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Objects;

/**
 * The reference lists of the DCIS: the factions (tenants) come from the table {@code dcis_faction} (ADR-043), the cosms
 * from the configuration ({@link CatalogProperties}). A deleted faction is no longer known.
 */
public class PersistedCatalogReferenceAdapter implements CatalogReferencePort {
    private final FactionPersistencePort factions;
    private final CatalogProperties properties;

    /**
     * @param factions   the persistence of the factions.
     * @param properties the configured cosms.
     */
    public PersistedCatalogReferenceAdapter(final FactionPersistencePort factions, final CatalogProperties properties) {
        this.factions = Objects.requireNonNull(factions, "factions");
        this.properties = Objects.requireNonNull(properties, "properties");
    }

    @Override
    public List<String> factions() {
        return factions.findAllActive().stream().map(Faction::getSlug).toList();
    }

    @Override
    public Map<String, String> factionNames() {
        Map<String, String> names = new LinkedHashMap<>();
        factions.findAllActive().forEach(faction -> names.put(faction.getSlug(), faction.getName()));
        return Collections.unmodifiableMap(names);
    }

    @Override
    public Map<String, UUID> cosmIds() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(properties.getCosmIds()));
    }

    @Override
    public List<String> cosms() {
        return List.copyOf(properties.getCosms());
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
}
