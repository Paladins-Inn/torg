/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The factions of Core Earth News, the tenants of the portal (ADR-043, ADR-065). The DCIS sends no events of its
 * factions, so the catalogue comes from the configuration {@code cen.factions}; it MUST contain {@value #DEFAULT}.
 */
public final class FactionCatalogue {
    /** The Delphi Council: the default faction and the default article of a decision point. */
    public static final String DEFAULT = "delphi-council";

    /** Possessive, so a long input needs neither a deep stack nor backtracking. */
    private static final Pattern SLUG = Pattern.compile("[a-z0-9]++(?:-[a-z0-9]++)*+");

    private final List<String> slugs;

    /**
     * @param slugs the slugs of the factions, in the order of the lists of the editors.
     * @throws IllegalArgumentException if a slug is malformed or {@value #DEFAULT} is missing.
     */
    public FactionCatalogue(final List<String> slugs) {
        Set<String> checked = new LinkedHashSet<>();
        for (String slug : slugs == null ? List.<String>of() : slugs) {
            if (slug == null || !SLUG.matcher(slug).matches()) {
                throw new IllegalArgumentException("A faction slug must be lower-case words with hyphens: " + slug);
            }
            checked.add(slug);
        }
        if (!checked.contains(DEFAULT)) {
            throw new IllegalArgumentException("The factions must contain " + DEFAULT + ".");
        }
        this.slugs = List.copyOf(checked);
    }

    /**
     * @return the slugs, in the configured order.
     */
    public List<String> slugs() {
        return slugs;
    }

    /**
     * @param slug a slug; may be {@code null}.
     * @return {@code true} if the faction is in the catalogue.
     */
    public boolean contains(final String slug) {
        return slug != null && slugs.contains(slug);
    }

    /**
     * Selects the factions that get a draft of a source object: every faction for a decision point, else the factions of
     * the object that the catalogue lists, in the order of the catalogue.
     *
     * @param source the source object.
     * @return the slugs of the factions.
     */
    public List<String> draftFactions(final SourceObject source) {
        if (source.ref().kind().isCampaignWide()) {
            return slugs;
        }
        return slugs.stream().filter(source.factions()::contains).toList();
    }
}
