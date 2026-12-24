/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The create and edit form of a faction. Slug and cosm are inputs only when creating; they never change afterwards.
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
 * @param cosm          the slug of the selected cosm; the stored one when editing.
 * @param cosms         the cosm select box; used when creating.
 * @param cosmBadge     the cosm as badge; shown when editing, because the cosm never changes; {@code null} when
 *                      creating.
 * @param cosmId        the ID of the cosm in the Torg Codex; shown when editing, {@code null} when creating.
 * @param systemName    the system name field.
 * @param historyEntry  the History entry input, prefilled with the default text of the change (ADR-053).
 * @param historyUrl    the history fragment of the History modal; {@code null} when creating.
 * @param deleteUrl     the target of the delete confirmation; {@code null} when creating.
 * @param errors        the errors to show at the top of the form.
 * @param version       the version the form was opened with, carried back in a hidden field and never shown (to-do
 *                      37); {@code null} when creating.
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
        String cosm,
        List<Option> cosms,
        CosmBadge cosmBadge,
        String cosmId,
        String systemName,
        String historyEntry,
        String historyUrl,
        String deleteUrl,
        List<String> errors,
        String version
) {
}
