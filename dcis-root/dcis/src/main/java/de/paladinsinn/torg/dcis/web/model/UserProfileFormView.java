/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The edit form of a user profile (ADR-056). Roles, identity, and email address are not part of it.
 *
 * @param frame           the layout data.
 * @param id              the id of the profile.
 * @param action          the URL the form is posted to.
 * @param cancelUrl       where cancel leads to.
 * @param version         the version the user opened (optimistic locking).
 * @param name            the name field.
 * @param publiclyVisible the visibility check box.
 * @param blacklist       the candidates of the blacklist; the blocked ones are selected.
 * @param historyEntry    the History entry input, prefilled with the default text (ADR-053).
 * @param historyUrl      the history fragment of the History modal.
 * @param errors          the errors to show at the top of the form.
 * @param zones           the options of the time zone select (ADR-044), the zone of the profile selected.
 */
public record UserProfileFormView(
        Frame frame,
        String id,
        String action,
        String cancelUrl,
        Integer version,
        String name,
        boolean publiclyVisible,
        List<Option> blacklist,
        String historyEntry,
        String historyUrl,
        List<String> errors,
        List<Option> zones
) {
}
