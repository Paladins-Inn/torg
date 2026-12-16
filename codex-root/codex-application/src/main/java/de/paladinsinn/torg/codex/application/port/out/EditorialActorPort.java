/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import java.util.Optional;
import java.util.UUID;

/** Resolves the local editor identity of the current, already authenticated editorial request. */
public interface EditorialActorPort {

    /** The local editor UUID, or empty without valid editorial credentials or for a closed account. */
    Optional<UUID> currentEditor();
}
