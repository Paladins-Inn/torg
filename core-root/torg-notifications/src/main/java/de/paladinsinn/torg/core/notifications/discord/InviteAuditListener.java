/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

/** Receives the audit events of the invitations; the auto-configuration publishes them as Spring events. */
@FunctionalInterface
public interface InviteAuditListener {
    /** @param event a {@link DiscordInviteCreated} or a {@link DiscordInviteRevoked} */
    void onAudit(Record event);
}
