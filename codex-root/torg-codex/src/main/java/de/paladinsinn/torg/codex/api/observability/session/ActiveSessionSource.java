/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

/**
 * Driven port of the session gauges: a snapshot of the active HTTP sessions. Implementations must never expose
 * session ids or any personal data, only counts.
 */
public interface ActiveSessionSource {

    /** Returns the current counts; never {@code null}. */
    SessionCounts counts();
}
