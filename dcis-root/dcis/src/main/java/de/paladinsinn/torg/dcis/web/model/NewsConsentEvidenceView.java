/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The admin page with the evidences of the consents (ADR-041).
 *
 * @param frame     the layout data.
 * @param operative the id of the operative of the search, as entered; empty for every operative.
 * @param profile   the id of the user profile of the search, as entered; empty for every profile.
 * @param errors    the fields of the search that hold no id, as messages.
 * @param returnTo  the present page of the list; the buttons lead back to it.
 * @param rows      the evidences of the page.
 * @param paging    the paging.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentEvidenceView(Frame frame, String operative, String profile, List<String> errors,
                                      String returnTo,
                                      List<NewsConsentEvidenceRow> rows, Paging paging) {
}
