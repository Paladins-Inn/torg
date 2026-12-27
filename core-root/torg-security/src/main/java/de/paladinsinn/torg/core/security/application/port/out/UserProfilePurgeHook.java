/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import java.util.UUID;

/**
 * Driven port: runs before the purge deletes a closed user profile (ADR-064). An application implements it to remove
 * or pseudonymize its own data of the profile, for example the operatives of the DCIS (ADR-041), so that nothing of
 * the application refers to the deleted profile anymore. The hook runs in the transaction of the purge of that one
 * profile, while the row of the profile is locked; a hook that fails rolls the purge of the profile back.
 */
@FunctionalInterface
public interface UserProfilePurgeHook {
    /**
     * @param profileId the id of the closed profile that the purge deletes next; the profile still exists.
     */
    void beforePurge(UUID profileId);
}
