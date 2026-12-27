/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import java.util.Objects;
import java.util.UUID;

/**
 * Framework-free Spring event: the background library sync of a user profile ended without the library (ADR-023,
 * ADR-055). Only a run that an OpenID Connect sign-in started with the DriveThruRPG key of the profile carries the
 * profile, so a sign-in with a bare DriveThruRPG key never leads to this event. The adapter of the notifications in
 * {@code torg-codex} turns it into a notification by the preferred channel of the profile.
 *
 * @param profileId      the id of the user profile that started the run
 * @param runId          the id of the sync run, for the log
 * @param reauthRequired {@code true} if the DriveThruRPG session ended and the user has to sign in again,
 *                       {@code false} if the sync failed
 */
public record LibrarySyncFailedForProfile(UUID profileId, UUID runId, boolean reauthRequired) {
    /**
     * Validates the event.
     */
    public LibrarySyncFailedForProfile {
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(runId, "runId");
    }
}
