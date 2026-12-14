/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * The factions (tenants) and cosms known to the DCIS, read from the configuration ({@code dcis.catalog}). The display
 * names are translated in the catalog bundles; a faction catalog in the Torg Codex replaces this adapter later
 * (ADR-043).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "dcis.catalog")
public class ConfiguredCatalogReferenceAdapter implements CatalogReferencePort {
    /** The faction the root page redirects to. */
    private String defaultFaction = Operative.DEFAULT_FACTION;
    /** The slugs of the configured factions. */
    private List<String> factions = List.of(Operative.DEFAULT_FACTION);
    /** The slugs of the configured cosms. */
    private List<String> cosms = List.of(Operative.CORE_EARTH);

    @Override
    public List<String> factions() {
        return List.copyOf(factions);
    }

    @Override
    public List<String> cosms() {
        return List.copyOf(cosms);
    }
}
