/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Resolves the tenant (faction) of a request (ADR-043): a slug named by a request must be one of the known factions
 * of the table {@code dcis_faction}; a request that names none gets the default faction.
 */
@Component
public class Factions {
    private final CatalogReferencePort catalog;
    private final String defaultFaction;

    /**
     * @param catalog        the known factions.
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
     * @return the slug, if it is a known faction.
     * @throws UnknownFactionException if the faction is not known.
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
     * @return the known faction.
     * @throws UnknownFactionException if the request names a faction that is not known.
     */
    public String resolve(final String slug) {
        return slug == null ? defaultFaction : require(slug);
    }

    /**
     * @param slug the faction slug, may be {@code null}.
     * @return {@code true} if the faction is known.
     */
    public boolean isKnown(final String slug) {
        return catalog.isKnownFaction(slug);
    }

    /**
     * @return the slugs of all known factions.
     */
    public List<String> all() {
        return catalog.factions();
    }

    /**
     * The display names of the factions: the translation {@code faction.<slug>} of the bundles, else the name stored
     * with the faction (the name that the faction list shows), else the humanised slug.
     *
     * @param t the localizer of the current language.
     * @return the function from a faction slug to its display name; it reads the stored names once.
     */
    public UnaryOperator<String> labels(final MessageLocalizer t) {
        Map<String, String> names = catalog.factionNames();
        return slug -> {
            String key = "faction." + slug;
            String translated = t.lookup(key);
            if (!key.equals(translated)) {
                return translated;
            }
            String name = names.get(slug);
            return name != null ? name : t.label("faction", slug);
        };
    }

    /**
     * @return the slugs of all configured cosms.
     */
    public List<String> cosms() {
        return catalog.cosms();
    }

    /**
     * @return the slugs of the cosms of the Torg Codex that a faction may have, in the order of the selection.
     */
    public List<String> codexCosms() {
        return List.copyOf(catalog.cosmIds().keySet());
    }

    /**
     * @return the default faction.
     */
    public String defaultFaction() {
        return defaultFaction;
    }
}
