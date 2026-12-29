/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * Writes the history of the user profiles from their events, apart from the actions (ADR-053): the
 * {@code HistoryWriter} of {@code torg-persistence} stores the entries after the commit of the change.
 */
package de.paladinsinn.torg.core.security.history;
