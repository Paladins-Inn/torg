/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import java.util.Objects;
import java.util.Optional;

/**
 * A request for one invitation to the Discord server of a tenant.
 *
 * @param tenant           the tenant
 * @param purpose          the purpose that selects the Discord channel of the sender profile, such as {@code welcome}
 * @param callerId         the id of the person who invites; the rate limit and the audit event use it
 * @param subjectReference an opaque reference of the invited person for the audit event, such as an operative id
 * @param targetUserId     the Discord user the invitation is limited to, if the account is linked
 * @param grantRoles       grants the invitation roles of the sender profile on join
 */
public record InviteRequest(String tenant, String purpose, String callerId, String subjectReference,
                            Optional<String> targetUserId, boolean grantRoles) {
    public InviteRequest {
        Objects.requireNonNull(tenant, "tenant");
        Objects.requireNonNull(purpose, "purpose");
        Objects.requireNonNull(callerId, "callerId");
        targetUserId = Objects.requireNonNullElse(targetUserId, Optional.empty());
        targetUserId.ifPresent(id -> {
            if (!id.matches("\\d{1,20}")) {
                throw new IllegalArgumentException("targetUserId must be a Discord id");
            }
        });
    }

    @Override
    public String toString() {
        return "InviteRequest[" + tenant + ", " + purpose + ", targeted=" + targetUserId.isPresent() + "]";
    }
}
