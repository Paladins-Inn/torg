/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;
import java.util.Map;

/**
 * The form to rate a decision point (ADR-062): XP per faction and the text of the history entry. The long text, the
 * world history, must not be empty; it is changed in the edit form.
 *
 * @param frame        the layout data.
 * @param action       the target of the form.
 * @param cancelUrl    the detail page.
 * @param editUrl      the edit form, for the long text.
 * @param name         the name of the decision point.
 * @param expectedXp   the XP per faction of the rating that the form was opened with, sent back hidden; empty without a
 *                     rating.
 * @param again        whether the decision point is rated already.
 * @param longTextMissing whether the long text is empty, so the rating will be refused.
 * @param rows         the factions with their XP.
 * @param historyEntry the text of the history entry.
 * @param errors       the localised errors.
 */
public record DecisionPointRatingView(Frame frame, String action, String cancelUrl, String editUrl, String name,
                                      Map<String, Integer> expectedXp, boolean again, boolean longTextMissing, List<RatingRow> rows,
                                      String historyEntry, List<String> errors) {
}
