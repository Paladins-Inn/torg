/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * Writes the history from the domain events, apart from the actions (ADR-053): an action commits first, and its entries
 * follow in a transaction of their own. {@code HistoryWriter} does this for every application; the recorder of the
 * user profiles uses it here, and the DCIS uses it for its data objects.
 */
package de.paladinsinn.torg.core.security.history;
