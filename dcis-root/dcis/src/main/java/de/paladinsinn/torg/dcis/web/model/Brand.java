/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.dcis.domain.model.Faction;

/**
 * The brand of the page: the system name and the cosm logo of the selected faction (ADR-043). The name is always
 * shown as text; the logo is decorative.
 *
 * @param name    the system name: the one of the faction, else the default name.
 * @param logoUrl the URL of the cosm logo, {@code null} for none.
 */
public record Brand(String name, String logoUrl) {
    /**
     * @param faction     the selected faction, {@code null} if it is unknown.
     * @param defaultName the default system name.
     * @param ctx         the context path.
     * @return the brand of the faction; the default name without logo if the faction is unknown or its cosm has no
     * logo.
     */
    public static Brand of(final Faction faction, final String defaultName, final String ctx) {
        if (faction == null) {
            return new Brand(defaultName, null);
        }
        String logo = CosmBadge.logoFile(faction.getCosm());
        return new Brand(faction.displaySystemName(defaultName),
                logo == null ? null : ctx + "/themes/dcis/icons/" + logo);
    }
}
