/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;
import java.util.Set;

/**
 * The factions for which a commander runs missions and notes to operatives: the form of the owner and the admins, or
 * the plain list for everybody else.
 *
 * @param editable whether the viewer may change the choice.
 * @param url      the target of the form.
 * @param shown    the factions that were stored when the form was opened, sent back hidden.
 * @param choices  all factions with the stored ones checked if the viewer edits; only the chosen ones otherwise.
 */
public record CommanderFactionsView(boolean editable, String url, Set<String> shown, List<FactionChoice> choices) {
}
