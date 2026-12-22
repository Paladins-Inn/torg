/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.access.EditorialScope;

/** Effective grants for one catalog operation; never persist or reuse them across requests. */
public interface EditorialPermissionsPort {
    enum Operation { READ, WRITE }

    /**
     * Effective grants of the current caller for the operation.
     * @throws UnavailableException when a required authorization service cannot be reached
     */
    EditorialScope.Grants current(Operation operation);

    /**
     * Whether the current caller is the chief editor, for operations that need no publication grants such as
     * display-name changes.
     * @throws UnavailableException when a required authorization service cannot be reached
     */
    default boolean chief() {
        return current(Operation.READ).chief();
    }

    /**
     * The authorization service required to establish the effective grants is unavailable. Callers fail closed and
     * report the outage without retrying under weaker permissions.
     */
    final class UnavailableException extends RuntimeException {
        // Explicit constructor: it only passes a fixed message to super(...) without a stack trace; Lombok has no feature for that.
        public UnavailableException() {
            super("Editorial authorization service unavailable", null, false, false);
        }
    }
}
