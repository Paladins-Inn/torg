/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;

/**
 * The filtered, paged list of the rows or of the operatives of a decision point
 * ({@code fragments/decisionPointOutcomes.jte}, ADR-062).
 *
 * @param id         the HTML id of the list; the filter form and the pager swap it.
 * @param t          the localizer.
 * @param action     the URL of the list, the target of the filter form.
 * @param operatives {@code true} for the operatives, {@code false} for the rows.
 * @param outcomes   the options of the filter of the success level.
 * @param sources    the options of the filter of the source.
 * @param targets    the options of the filter of one mission or report, grouped.
 * @param rows       the rows of the page; empty for the operatives.
 * @param members    the operatives of the page; empty for the rows.
 * @param paging     the paging.
 */
public record OutcomeListView(String id, MessageLocalizer t, String action,
                              boolean operatives, List<Option> outcomes, List<Option> sources,
                              List<OptionGroup> targets, List<OutcomeRowView> rows,
                              List<OutcomeOperativeView> members, Paging paging) {
}
