/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationDetailView;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationFormView;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationRow;

import java.util.List;
import java.util.function.Function;

/**
 * An admin page of the system information (ADR-059). Exactly one of {@code detail}, {@code form}, and {@code rows} is
 * filled, except on the page of the current message without a message, where all three are empty.
 *
 * @param frame      the layout data.
 * @param heading    the heading of the page.
 * @param text       the UI texts of the shared fragments.
 * @param currentUrl the page of the current message.
 * @param historyUrl the page of the old messages.
 * @param newUrl     the form of a new message.
 * @param active     the entry of the sub menu that is open: {@code current}, {@code history}, or {@code new}; empty
 *                   for a message that is opened from the history.
 * @param detail     the view of one message; {@code null} for none.
 * @param form       the view of the form; {@code null} for none.
 * @param rows       the rows of the history; {@code null} for none.
 * @param paging     the paging of the history; {@code null} for none.
 */
public record SystemInformationPageView(
        Frame frame,
        String heading,
        Function<String, String> text,
        String currentUrl,
        String historyUrl,
        String newUrl,
        String active,
        SystemInformationDetailView detail,
        SystemInformationFormView form,
        List<SystemInformationRow> rows,
        Paging paging
) {
}
