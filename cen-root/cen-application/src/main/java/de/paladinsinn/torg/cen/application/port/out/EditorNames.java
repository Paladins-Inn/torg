/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: the display names of the user profiles of the editors, the names of the authors of the articles (ADR-071).
 */
@FunctionalInterface
public interface EditorNames {
    /** Names nobody, for use cases without authors. */
    EditorNames NONE = profile -> Optional.empty();

    /**
     * @param profile the id of a user profile.
     * @return its display name; empty if the profile is missing or has no display name.
     */
    Optional<String> displayName(UUID profile);
}
