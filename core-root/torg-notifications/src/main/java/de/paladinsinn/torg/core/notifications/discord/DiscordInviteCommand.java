/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

/**
 * Driving port of the Discord invitations (I2, ADR-055): one invitation per person, unique, valid for one use, and
 * short-lived. The producer MUST check that the caller may invite before it calls this port; the port limits the
 * number of invitations per tenant and caller and reports an audit event without the invitation code. The producer
 * sends the link with {@code NotificationCommand}.
 */
public interface DiscordInviteCommand {
    /**
     * @return the invitation
     * @throws IllegalArgumentException     for an unknown tenant or purpose
     * @throws InviteLimitExceededException if the caller created too many invitations
     * @throws DiscordInviteException       if Discord refused the invitation
     */
    DiscordInvite create(InviteRequest request);

    /**
     * Revokes an invitation of the tenant; an invitation that no longer exists counts as revoked. The producer MUST
     * check that the caller may revoke. Only an invitation to a Discord channel of the tenant's sender profile in the
     * tenant's server is revoked; the revocations count towards the rate limit of the caller.
     *
     * @throws IllegalArgumentException     for an unknown tenant
     * @throws InviteLimitExceededException if the caller made too many requests
     * @throws DiscordInviteException       if the invitation belongs to another server or channel
     *                                      ({@code discord-foreign-invite}) or Discord refused the revocation
     */
    void revoke(String tenant, String callerId, String code);
}
