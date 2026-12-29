/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history.web;

import java.util.List;

/**
 * The filter of a history.
 *
 * @param types             the types, the first option stands for all.
 * @param mayIncludeDeleted whether the reader may ask for deleted entries (ADR-007).
 * @param includeDeleted    whether deleted entries are shown.
 */
public record HistoryFilter(List<HistoryOption> types, boolean mayIncludeDeleted, boolean includeDeleted) {
}
