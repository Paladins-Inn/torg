/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: the user profile that acts in the current thread (ADR-066). A revision of the change log stores its id.
 * {@code torg-security} provides the implementation; without one, no revision names a user profile.
 */
@FunctionalInterface
public interface ActingProfile {
    /**
     * @return the id of the user profile of the current user; empty for a job, for the consumer of a message, and for a
     *         user without a profile.
     */
    Optional<UUID> current();
}
