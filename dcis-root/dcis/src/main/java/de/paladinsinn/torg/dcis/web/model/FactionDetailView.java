/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The read-only detail page of a faction.
 *
 * @param frame       the layout data.
 * @param id          the id of the faction.
 * @param slug        the slug.
 * @param name        the display name.
 * @param description the description, {@code null} for none.
 * @param cosm        the cosm as badge.
 * @param cosmId      the ID of the cosm in the Torg Codex.
 * @param systemName  the system name that the faction sets, {@code null} for the default.
 * @param created     when the faction was created.
 * @param modified    when the faction was last modified.
 * @param canEdit     whether the viewer may edit and delete the faction (ORGA, ADMIN).
 * @param editUrl     the edit page.
 * @param deleteUrl   the target of the delete confirmation.
 * @param historyUrl  the history fragment, loaded by the History tab (ADR-053).
 * @param xp          the XP balance of the faction (ADR-062); {@code null} if the page shows none.
 */
public record FactionDetailView(
        Frame frame,
        String id,
        String slug,
        String name,
        String description,
        CosmBadge cosm,
        String cosmId,
        String systemName,
        String created,
        String modified,
        boolean canEdit,
        String editUrl,
        String deleteUrl,
        String historyUrl,
        FactionXpView xp
) {
    /**
     * Without the XP balance.
     *
     * @param frame       the layout data.
     * @param id          the id of the faction.
     * @param slug        the slug.
     * @param name        the display name.
     * @param description the description.
     * @param cosm        the cosm as badge.
     * @param cosmId      the ID of the cosm in the Torg Codex.
     * @param systemName  the system name.
     * @param created     when the faction was created.
     * @param modified    when the faction was last modified.
     * @param canEdit     whether the viewer may edit and delete the faction.
     * @param editUrl     the edit page.
     * @param deleteUrl   the target of the delete confirmation.
     * @param historyUrl  the history fragment.
     */
    // Explicit constructor: it keeps the signature from before the XP balances (ADR-062).
    public FactionDetailView(final Frame frame, final String id, final String slug, final String name,
                             final String description, final CosmBadge cosm, final String cosmId,
                             final String systemName, final String created, final String modified,
                             final boolean canEdit, final String editUrl, final String deleteUrl,
                             final String historyUrl) {
        this(frame, id, slug, name, description, cosm, cosmId, systemName, created, modified, canEdit, editUrl,
                deleteUrl, historyUrl, null);
    }
}
