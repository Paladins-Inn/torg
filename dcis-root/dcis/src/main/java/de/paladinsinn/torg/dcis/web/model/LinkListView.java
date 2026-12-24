/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;

/**
 * A paged list of a tab of a decision point ({@code fragments/decisionPointLinks.jte}): the missions, the reports, or the
 * notes to operatives (ADR-062).
 *
 * @param id     the HTML id of the list; the pager swaps it.
 * @param t      the localizer.
 * @param empty  the localised text of an empty list.
 * @param rows   the entries of the page.
 * @param paging the paging.
 */
public record LinkListView(String id, MessageLocalizer t, String empty,
                           List<LinkRow> rows, Paging paging) {
}
