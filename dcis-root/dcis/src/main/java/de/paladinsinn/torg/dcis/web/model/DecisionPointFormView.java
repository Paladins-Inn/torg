/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The form to create or change a decision point (ADR-062). The image is an image of the shared image function
 * (ADR-042): the id or address of a stored image, or an upload.
 *
 * @param frame            the layout data.
 * @param create           whether a decision point is created.
 * @param action           the target of the form.
 * @param cancelUrl        the page the cancel link leads to.
 * @param shownRated       whether the decision point was rated when the form was opened, sent back hidden.
 * @param shownFactions    the factions that were assigned when the form was opened, sent back hidden.
 * @param name             the name.
 * @param shortDescription the short description.
 * @param longText         the world history as Markdown.
 * @param image            the id of the stored image as text; {@code null} for none.
 * @param imageSrc         the preview of the image; {@code null} for none.
 * @param earliestStart    the value of the date field of the earliest start.
 * @param target           the value of the date field of the target.
 * @param factions         the options of the factions.
 * @param factionsLocked   whether the factions no longer change (a rated decision point).
 * @param historyEntry     the text of the history entry.
 * @param errors           the localised errors.
 * @param ced              the Core Earth Date (CED) as {@code yyyy-MM-dd} (ADR-062).
 */
public record DecisionPointFormView(Frame frame, boolean create, String action, String cancelUrl, boolean shownRated,
                                    List<String> shownFactions,
                                    String name, String shortDescription, String longText, String image,
                                    String imageSrc, String earliestStart, String target, List<Option> factions,
                                    boolean factionsLocked, String historyEntry, List<String> errors, String ced) {
}
