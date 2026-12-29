/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import java.util.Optional;
import java.util.UUID;

/** Driven port: may the caller send the factions and cosms again (ADR-025)? */
@FunctionalInterface
public interface CatalogRepeatPermissionPort {
    /**
     * Checks the caller.
     *
     * @return the user profile of the caller if it is a chief editor or an admin, otherwise empty
     */
    Optional<UUID> permittedCaller();
}
