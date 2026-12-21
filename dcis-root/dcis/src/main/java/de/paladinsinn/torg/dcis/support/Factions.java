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
 * Resolves the tenant (faction) of a request (ADR-043): a slug named by a request must be one of the configured
 * factions; a request that names none gets the default faction.
 */
@Component
public class Factions {
    private final CatalogReferencePort catalog;
    private final String defaultFaction;

    /**
     * @param catalog        the configured factions.
     * @param defaultFaction the faction of requests that name none.
     */
    public Factions(
            final CatalogReferencePort catalog,
            @Value("${dcis.catalog.default-faction:delphi-council}") final String defaultFaction) {
        this.catalog = catalog;
        this.defaultFaction = defaultFaction;
    }

    /**
     * @param slug the faction slug named by the request.
     * @return the slug, if it is a configured faction.
     * @throws UnknownFactionException if the faction is not configured.
     */
    public String require(final String slug) {
        if (!isKnown(slug)) {
            throw new UnknownFactionException(slug);
        }
        return slug;
    }

    /**
     * The tenant of lists, searches, and creation: the faction named by the request, or the default faction.
     *
     * @param slug the faction slug named by the request; {@code null} if the request names none.
     * @return the configured faction.
     * @throws UnknownFactionException if the request names a faction that is not configured.
     */
    public String resolve(final String slug) {
        return slug == null ? defaultFaction : require(slug);
    }

    /**
     * @param slug the faction slug, may be {@code null}.
     * @return {@code true} if the faction is configured.
     */
    public boolean isKnown(final String slug) {
        return catalog.isKnownFaction(slug);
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
