/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * An error page.
 *
 * @param frame   the layout data.
 * @param title   the message key of the headline.
 * @param text    the message key of the explanation.
 * @param backUrl the list the page leads back to.
 */
public record ErrorView(Frame frame, String title, String text, String backUrl) {
}
