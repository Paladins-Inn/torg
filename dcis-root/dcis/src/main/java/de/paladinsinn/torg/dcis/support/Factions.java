/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/**
 * Resolves the tenant (faction) of a request (ADR-043): a slug named by a request must be one of the known factions
 * of the table {@code dcis_faction}; a request that names none gets the default faction.
 */
@Component
@RequiredArgsConstructor
public class Factions {
    private final CatalogReferencePort catalog;
    @Value("${dcis.catalog.default-faction:delphi-council}")
    private final String defaultFaction;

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
     * The factions that a form offers: those that somebody can choose, and those of the object that it shows. A faction
     * that the Torg Codex deleted while it had active operatives is offered nowhere else (ADR-043).
     *
     * @param kept the slugs of the factions that the object has already.
     * @return the slugs in the order of all factions.
     */
    public List<String> choices(final Collection<String> kept) {
        List<String> withdrawn = catalog.withdrawnFactions();
        return all().stream().filter(slug -> !withdrawn.contains(slug) || kept.contains(slug)).toList();
    }

    /**
     * The cosms that a form offers: those that somebody can choose, and the one of the object that it shows. A deleted cosm
     * is offered nowhere else (ADR-043).
     *
     * @param kept the slug of the cosm that the object has already, or {@code null}.
     * @return the slugs in the order of the names.
     */
    public List<String> cosmChoices(final String kept) {
        List<String> cosms = catalog.cosms();
        return kept == null || cosms.contains(kept) || !catalog.cosmNames().containsKey(kept) ? cosms
                : Stream.concat(cosms.stream(), Stream.of(kept)).toList();
    }

    /**
     * @param t the localizer of the request.
     * @return the display name of a cosm by its slug, see {@link #cosmLabel(MessageLocalizer, String)}.
     */
    public UnaryOperator<String> cosmLabels(final MessageLocalizer t) {
        return slug -> cosmLabel(t, slug);
    }

    /**
     * The display name of a cosm: the translation, otherwise the name that the Torg Codex sent (ADR-043, ADR-044).
     *
     * @param t    the localizer of the request.
     * @param slug the slug of the cosm.
     * @return the display name; a name built from the slug if the cosm is unknown.
     */
    public String cosmLabel(final MessageLocalizer t, final String slug) {
        String key = "cosm." + slug;
        String translated = t.lookup(key);
        if (!key.equals(translated)) {
            return translated;
        }
        String name = catalog.cosmNames().get(slug);
        return name != null ? name : t.label("cosm", slug);
    }

    /**
     * @return the default faction.
     */
    public String defaultFaction() {
        return defaultFaction;
    }
}
