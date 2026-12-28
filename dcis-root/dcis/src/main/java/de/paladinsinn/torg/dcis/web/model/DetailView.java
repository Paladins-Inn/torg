/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

/**
 * The read-only detail page. {@code owner} and {@code notes} are {@code null} unless the viewer may see them.
 *
 * @param frame       the layout data.
 * @param id          the operative id.
 * @param name        the name.
 * @param cosm        the cosm as badge.
 * @param occupation  the occupation, {@code null} for none.
 * @param xp          the XP with the clearance, e.g. "10 (α - Alpha)".
 * @param status      the status display name.
 * @param hired       when the operative was created.
 * @param modified    when the operative was last modified.
 * @param retiredAt   when the operative was retired, empty for none.
 * @param description the public description, {@code null} for none.
 * @param owner       the name of the user profile that owns the operative, or the organisation; only for the owner,
 *                    ORGA, JUDGE, and ADMIN (ADR-041).
 * @param notes       the internal notes; only for privileged users.
 * @param portrait    the portrait source, {@code null} for none.
 * @param canEdit     whether the viewer may edit the operative; never for a pseudonymized, retired operative.
 * @param editUrl     the edit page.
 * @param historyUrl  the history fragment, loaded by the History tab (ADR-053).
 * @param canReactivate whether the viewer may reactivate the retired operative.
 * @param reactivateUrl the action that reactivates the operative.
 * @param canDelete     whether the viewer may delete (pseudonymize) the operative; never for a pseudonymized, retired
 *                      operative.
 * @param deleteUrl     the action that deletes (pseudonymizes) the operative.
 * @param canAssignOwner whether the viewer may assign the operative to another owner: ORGA, JUDGE, or ADMIN
 *                       (ADR-041).
 * @param assignOwnerUrl the page that assigns the new owner.
 */
public record DetailView(
        Frame frame,
        String id,
        String name,
        CosmBadge cosm,
        String occupation,
        String xp,
        String status,
        String hired,
        String modified,
        String retiredAt,
        String description,
        String owner,
        String notes,
        FramedImage portrait,
        boolean canEdit,
        String editUrl,
        String historyUrl,
        boolean canReactivate,
        String reactivateUrl,
        boolean canDelete,
        String deleteUrl,
        boolean canAssignOwner,
        String assignOwnerUrl
) {
}
