/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import java.time.Instant;
import java.util.UUID;

/**
 * Audit event of a revoked invitation, without the invitation code.
 *
 * @param auditId   the id of this event
 * @param tenant    the tenant
 * @param callerId  the person who revoked
 * @param revokedAt the time of the revocation
 */
public record DiscordInviteRevoked(UUID auditId, String tenant, String callerId, Instant revokedAt) {
}
