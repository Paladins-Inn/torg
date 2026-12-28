/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

/**
 * A domain event of a use case that changes a data object or records a fact about it (ADR-053, ADR-060). The central
 * history recorder writes the entries of {@link #history()} after the commit of the use case (the legal ones in its
 * transaction), and the adapter of the
 * module {@code dcis} sends the events of the published areas to other systems after the commit (ADR-003).
 *
 * @author klenkes74
 * @since 4.1.0
 */
public non-sealed interface HistoryEvent extends DcisEvent {
    /**
     * @return the kind of change.
     */
    DcisChange change();

    /**
     * @return the history entries of the use case.
     */
    EventHistory history();
}
