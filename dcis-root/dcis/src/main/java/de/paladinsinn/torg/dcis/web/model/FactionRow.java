/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * A faction in the list.
 *
 * @param url  the detail page, addressed by the slug.
 * @param slug the slug.
 * @param name the display name.
 * @param cosm the cosm as badge.
 * @param xp   the localised XP balance (ADR-062); {@code null} if the list shows no balances.
 */
public record FactionRow(String url, String slug, String name, CosmBadge cosm, String xp) {
    /**
     * Without the XP balance.
     *
     * @param url  the detail page, addressed by the slug.
     * @param slug the slug.
     * @param name the display name.
     * @param cosm the cosm as badge.
     */
    // Explicit constructor: it keeps the signature from before the XP balances (ADR-062).
    public FactionRow(final String url, final String slug, final String name, final CosmBadge cosm) {
        this(url, slug, name, cosm, null);
    }
}
