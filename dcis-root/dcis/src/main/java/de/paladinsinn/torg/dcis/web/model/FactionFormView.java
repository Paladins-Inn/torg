/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The create and edit form of a faction. The slug is an input only when creating; it never changes afterwards.
 *
 * @param frame         the layout data.
 * @param create        whether a new faction is created.
 * @param action        the URL the form is posted to.
 * @param cancelUrl     where cancel leads to.
 * @param id            the id of the faction; {@code null} when creating.
 * @param slug          the slug: the input value when creating, the stored slug when editing.
 * @param slugMaxLength the longest slug.
 * @param created       when the faction was created; {@code null} when creating.
 * @param modified      when the faction was last modified; {@code null} when creating.
 * @param name          the name field.
 * @param description   the description field.
 * @param historyEntry  the History entry input, prefilled with the default text of the change (ADR-053).
 * @param historyUrl    the history fragment of the History modal; {@code null} when creating.
 * @param deleteUrl     the target of the delete confirmation; {@code null} when creating.
 * @param errors        the errors to show at the top of the form.
 */
public record FactionFormView(
        Frame frame,
        boolean create,
        String action,
        String cancelUrl,
        String id,
        String slug,
        int slugMaxLength,
        String created,
        String modified,
        String name,
        String description,
        String historyEntry,
        String historyUrl,
        String deleteUrl,
        List<String> errors
) {
}
