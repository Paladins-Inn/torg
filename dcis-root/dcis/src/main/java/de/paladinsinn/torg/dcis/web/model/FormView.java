/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;
import java.util.Map;

/**
 * The create and edit form.
 *
 * @param frame        the layout data.
 * @param create       whether a new operative is registered.
 * @param action       the URL the form is posted to.
 * @param cancelUrl    where cancel leads to.
 * @param id           the operative id; {@code null} when creating.
 * @param owner        the name of the user profile that owns the operative, or the organisation; {@code null} when
 *                     creating.
 * @param status       the status display name; {@code null} when creating.
 * @param hired        when the operative was created; {@code null} when creating.
 * @param modified     when the operative was last modified; {@code null} when creating.
 * @param retiredAt    when the operative was retired; {@code null} when creating.
 * @param retired      whether the operative is retired.
 * @param name         the name field.
 * @param cosms        the cosm select box.
 * @param occupation   the occupation field.
 * @param portraitUrl  the portrait URL field.
 * @param portraitSrc  the portrait source of the current portrait, {@code null} for none.
 * @param description  the description field.
 * @param xp           the XP field.
 * @param notes        the notes field.
 * @param privileged   whether XP and notes can be edited.
 * @param historyEntry the History entry input, prefilled with the default text of the change (ADR-053).
 * @param historyUrl   the history fragment of the History modal; {@code null} on the create form.
 * @param errors       the errors to show at the top of the form.
 * @param nameError    the error to show at the name field; {@code null} if the name is valid.
 * @param version      the version the form was opened with, carried back in a hidden field and never shown (to-do
 *                     37); {@code null} when creating.
 */
public record FormView(
        Frame frame,
        boolean create,
        String action,
        String cancelUrl,
        String id,
        String owner,
        String status,
        String hired,
        String modified,
        String retiredAt,
        boolean retired,
        String name,
        List<Option> cosms,
        String occupation,
        String portraitUrl,
        String portraitSrc,
        String description,
        String xp,
        String notes,
        boolean privileged,
        String historyEntry,
        String historyUrl,
        List<String> errors,
        String nameError,
        String version
) {
    /**
     * @return the messages of the error summary that belong to the name field, mapped to its id (A11Y-16).
     */
    public Map<String, String> errorFields() {
        return FieldErrors.of(errors, nameError, "f-name");
    }
}
