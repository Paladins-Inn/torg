/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

/** The caller created more invitations than the rate limit allows. */
public class InviteLimitExceededException extends RuntimeException {
    public InviteLimitExceededException() {
        super("Too many Discord invitations for this caller");
    }
}
