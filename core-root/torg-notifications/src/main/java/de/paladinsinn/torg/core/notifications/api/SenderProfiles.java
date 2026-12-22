/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.Optional;

/** Driven port: the sender profiles of the tenants, from the configuration. */
public interface SenderProfiles {
    /** @return the sender profile of the tenant */
    Optional<SenderProfile> find(String tenant);
}
