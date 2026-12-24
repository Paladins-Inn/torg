/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import java.util.List;
import java.util.UUID;

/**
 * What the fragment {@code torg/system-information/detail.jte} shows (ADR-059). The timestamps are formatted by the
 * application in the time zone of the user.
 *
 * @param id            the id of the message.
 * @param current       whether the message is the current message.
 * @param shown         whether the bar shows the message now.
 * @param texts         the rendered texts, the default language first.
 * @param start         the formatted start; {@code null} for at once.
 * @param end           the formatted end; {@code null} for until deleted.
 * @param created       the formatted creation time.
 * @param modified      the formatted time of the last change.
 * @param archived      the formatted time when the message stopped being current; {@code null} for the current one.
 * @param editUrl       the link to the form.
 * @param deleteAction  the target of the delete form (method POST); {@code null} hides the button, for example for an
 *                      old message.
 * @param backUrl       the target of the back link.
 * @param csrfParameter the name of the CSRF parameter; {@code null} without CSRF protection.
 * @param csrfToken     the CSRF token; {@code null} without CSRF protection.
 * @param author        the display name of the creator or last editor; {@code null} for older messages.
 */
public record SystemInformationDetailView(UUID id, boolean current, boolean shown,
                                          List<SystemInformationTextBlock> texts, String start, String end,
                                          String created, String modified, String archived, String editUrl,
                                          String deleteAction, String backUrl, String csrfParameter,
                                          String csrfToken, String author) {
    /** Copies the texts. */
    public SystemInformationDetailView {
        texts = List.copyOf(texts);
    }

    /**
     * A view without author, for callers that do not show it.
     *
     * @param id            the id of the message.
     * @param current       whether the message is current.
     * @param shown         whether the bar shows the message now.
     * @param texts         the rendered texts.
     * @param start         the formatted start.
     * @param end           the formatted end.
     * @param created       the formatted creation time.
     * @param modified      the formatted time of the last change.
     * @param archived      the formatted archive time.
     * @param editUrl       the link to the form.
     * @param deleteAction  the target of the delete form.
     * @param backUrl       the target of the back link.
     * @param csrfParameter the name of the CSRF parameter.
     * @param csrfToken     the CSRF token.
     */
    public SystemInformationDetailView(final UUID id, final boolean current, final boolean shown,
                                       final List<SystemInformationTextBlock> texts, final String start,
                                       final String end, final String created, final String modified,
                                       final String archived, final String editUrl, final String deleteAction,
                                       final String backUrl, final String csrfParameter, final String csrfToken) {
        this(id, current, shown, texts, start, end, created, modified, archived, editUrl, deleteAction, backUrl,
                csrfParameter, csrfToken, null);
    }
}
