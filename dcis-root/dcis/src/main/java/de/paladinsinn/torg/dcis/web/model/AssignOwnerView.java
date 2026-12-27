/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;
import java.util.Map;

/**
 * The page that gives an active operative without owner a new owner (ADR-041); JUDGE and ADMIN only.
 *
 * @param frame        the layout data.
 * @param id           the operative id.
 * @param name         the name of the operative.
 * @param action       the URL the form is posted to.
 * @param cancelUrl    the details page of the operative.
 * @param candidates   the active user profiles with the role HANDLER; the chosen one is selected.
 * @param historyEntry the History entry input, prefilled with the default text of the change (ADR-053).
 * @param errors       the errors to show at the top of the form.
 * @param ownerError   the error to show at the owner field; {@code null} if the owner is valid.
 */
public record AssignOwnerView(
        Frame frame,
        String id,
        String name,
        String action,
        String cancelUrl,
        List<Option> candidates,
        String historyEntry,
        List<String> errors,
        String ownerError
) {
    /**
     * @return the messages of the error summary that belong to the owner field, mapped to its id (A11Y-16).
     */
    public Map<String, String> errorFields() {
        return FieldErrors.of(errors, ownerError, "f-owner");
    }
}
