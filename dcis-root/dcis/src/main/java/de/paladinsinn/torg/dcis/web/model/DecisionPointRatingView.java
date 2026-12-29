/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;
import java.util.Map;

/**
 * The form to rate a decision point (ADR-062): XP per faction and the text of the history entry. The rating
 * publishes the long text, the world history, so the page shows it. It must not be empty; the edit form changes it.
 *
 * @param frame        the layout data.
 * @param action       the target of the form.
 * @param cancelUrl    the detail page.
 * @param editUrl      the edit form, for the long text.
 * @param name         the name of the decision point.
 * @param expectedXp   the XP per faction of the rating that the form was opened with, sent back hidden; empty without a
 *                     rating.
 * @param again        whether the decision point is rated already.
 * @param longText     the stored long text, which the form sends back; {@code null} if it is empty, so the rating will
 *                     be refused.
 * @param longTextHtml the sanitised HTML of the long text, which the rating publishes; {@code null} if it is empty.
 * @param rows         the factions with their XP.
 * @param historyEntry the text of the history entry.
 * @param errors       the localised errors.
 */
public record DecisionPointRatingView(Frame frame, String action, String cancelUrl, String editUrl, String name,
                                      Map<String, Integer> expectedXp, boolean again, String longText,
                                      String longTextHtml, List<RatingRow> rows,
                                      String historyEntry, List<String> errors) {
}
