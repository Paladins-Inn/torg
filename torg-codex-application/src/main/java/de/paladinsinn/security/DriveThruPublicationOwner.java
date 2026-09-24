/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;


import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 *
 *
 * @author klenkes74
 * @since 2026-09-13
 */
public interface DriveThruPublicationOwner {
    /**
     * @return unmodifiable list of owned codex ids for anonymous users
     */
    @NotNull
    List<String> ownedCodexIds();
}
