/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

/**
 * Lifecycle status of an interactive session's asynchronous DriveThruRPG library synchronization.
 */
public enum SyncStatus {
    IDLE,
    RUNNING,
    COMPLETED,
    FAILED,
    REAUTH_REQUIRED
}
