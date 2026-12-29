/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import java.time.Instant;
import java.util.UUID;

/**
 * A revision of one object (ADR-066).
 *
 * @param revision the number of the revision.
 * @param created  the time of the change.
 * @param actor    the user profile that acted; {@code null} for a job, for an event, and after the purge of the profile.
 *                 It is personal data: the caller decides who sees it (ADR-053).
 * @param kind     what the revision did with the object.
 */
public record ObjectRevision(long revision, Instant created, UUID actor, ChangeKind kind) {
}
