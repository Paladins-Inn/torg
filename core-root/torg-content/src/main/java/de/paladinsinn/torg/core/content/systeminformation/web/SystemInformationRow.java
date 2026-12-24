/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import java.util.UUID;

/**
 * One row of the fragment {@code torg/system-information/history.jte} (ADR-059). The timestamps are formatted by the
 * application in the time zone of the user.
 *
 * @param id        the id of the message.
 * @param excerpt   the beginning of the text in the default language.
 * @param start     the formatted start; {@code null} for at once.
 * @param end       the formatted end; {@code null} for until deleted.
 * @param archived  the formatted time when the message stopped being current; {@code null} for the current message.
 * @param current   whether the message is the current message.
 * @param detailUrl the link to the detail view.
 * @param editUrl   the link to the form.
 * @param author    the display name of the creator or last editor; {@code null} for older messages.
 */
public record SystemInformationRow(UUID id, String excerpt, String start, String end, String archived,
                                   boolean current, String detailUrl, String editUrl, String author) {
    /**
     * A row without author, for callers that do not show it.
     *
     * @param id        the id of the message.
     * @param excerpt   the beginning of the text in the default language.
     * @param start     the formatted start.
     * @param end       the formatted end.
     * @param archived  the formatted archive time.
     * @param current   whether the message is current.
     * @param detailUrl the link to the detail view.
     * @param editUrl   the link to the form.
     */
    public SystemInformationRow(final UUID id, final String excerpt, final String start, final String end,
                                final String archived, final boolean current, final String detailUrl,
                                final String editUrl) {
        this(id, excerpt, start, end, archived, current, detailUrl, editUrl, null);
    }
}
