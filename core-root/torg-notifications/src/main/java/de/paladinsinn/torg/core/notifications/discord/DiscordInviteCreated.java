/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import java.time.Instant;
import java.util.UUID;

/**
 * Audit event of a created invitation, without the invitation code and without the Discord user id.
 *
 * @param auditId          the id of this event
 * @param tenant           the tenant
 * @param purpose          the purpose
 * @param callerId         the person who invited
 * @param subjectReference the reference of the invited person from the request, may be {@code null}
 * @param targeted         whether the invitation is limited to one Discord user
 * @param rolesGranted     whether the invitation grants roles
 * @param expiresAt        the end of the validity
 */
public record DiscordInviteCreated(UUID auditId, String tenant, String purpose, String callerId,
                                   String subjectReference, boolean targeted, boolean rolesGranted,
                                   Instant expiresAt) {
}
