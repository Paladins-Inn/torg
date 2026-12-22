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
        String historyUrl
) {
}
