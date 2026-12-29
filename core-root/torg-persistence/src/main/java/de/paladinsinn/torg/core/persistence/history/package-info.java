/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The history of the data objects of every application (ADR-053, ADR-066).
 *
 * <ul>
 *     <li>{@code HistoryWriter} writes the history entries from the domain events, apart from the actions: an action commits
 *     first, and its entries follow in a transaction of their own.</li>
 *     <li>{@code Revisions} and {@code TorgRevision} are the revisions of the change log, which Hibernate Envers writes in
 *     the transaction of the action.</li>
 *     <li>{@code ChangeLog} compares an object before and after a revision.</li>
 *     <li>{@code ActingProfile} is the port that names the user profile that acts; {@code torg-security} implements
 *     it.</li>
 * </ul>
 */
package de.paladinsinn.torg.core.persistence.history;
