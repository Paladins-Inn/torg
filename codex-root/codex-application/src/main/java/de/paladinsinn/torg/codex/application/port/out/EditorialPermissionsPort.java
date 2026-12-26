/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.access.EditorialScope;

/**
 * Effective editorial grants of the current caller; never persist or reuse them across requests. The same grants
 * cover reading and writing: a record the caller may read editorially is also editable (ADR-025).
 */
public interface EditorialPermissionsPort {
    /**
     * Effective grants of the current caller for reading and writing.
     * @throws UnavailableException when a required authorization service cannot be reached
     */
    EditorialScope.Grants current();

    /**
     * Whether the current caller is the chief editor, for operations that need no publication grants such as
     * display-name changes.
     * @throws UnavailableException when a required authorization service cannot be reached
     */
    default boolean chief() {
        return current().chief();
    }

    /**
     * The authorization service required to establish the effective grants is unavailable. Callers fail closed and
     * report the outage without retrying under weaker permissions.
     */
    class UnavailableException extends RuntimeException {
        // Explicit constructor: it only passes a fixed message to super(...) without a stack trace; Lombok has no feature for that.
        public UnavailableException() {
            super("Editorial authorization service unavailable", null, false, false);
        }
    }
}
