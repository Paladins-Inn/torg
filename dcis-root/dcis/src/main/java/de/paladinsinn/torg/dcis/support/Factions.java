/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Resolves the tenant (faction) of a request: the slug in the path must be one of the configured factions
 * (ADR-043, multi-tenancy concept).
 */
@Component
public class Factions {
    private final CatalogReferencePort catalog;
    private final String defaultFaction;

    /**
     * @param catalog        the configured factions.
     * @param defaultFaction the faction the root page redirects to.
     */
    public Factions(
            final CatalogReferencePort catalog,
            @Value("${dcis.catalog.default-faction:delphi-council}") final String defaultFaction) {
        this.catalog = catalog;
        this.defaultFaction = defaultFaction;
    }

    /**
     * @param slug the faction slug from the request path.
     * @return the slug, if it is a configured faction.
     * @throws UnknownFactionException if the faction is not configured.
     */
    public String require(final String slug) {
        if (!catalog.isKnownFaction(slug)) {
            throw new UnknownFactionException(slug);
        }
        return slug;
    }

    /**
     * @return the slugs of all configured factions.
     */
    public List<String> all() {
        return catalog.factions();
    }

    /**
     * @return the slugs of all configured cosms.
     */
    public List<String> cosms() {
        return catalog.cosms();
    }

    /**
     * @return the default faction.
     */
    public String defaultFaction() {
        return defaultFaction;
    }
}
