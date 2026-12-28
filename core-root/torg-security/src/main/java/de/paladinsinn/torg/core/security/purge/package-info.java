/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The scheduled purge of closed user profiles (ADR-064), the driving adapter that every application uses: the job calls
 * {@code AccountLifecycle}, and the application adds its own steps through {@code UserProfilePurgeHook} (in the
 * transaction of a purge) and {@code ProfilePurgeCleanup} (at the end of a run).
 */
package de.paladinsinn.torg.core.security.purge;
