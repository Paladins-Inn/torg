/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The sender of a tenant (ADR-043, ADR-055): sender address and name, reply address, branding, the Discord server,
 * the Discord channels by purpose, and the roles that invitations MAY grant.
 *
 * @param tenant          the tenant
 * @param displayName     the sender name; also the brand name in the email frame
 * @param emailAddress    the sender address, may be {@code null} without email
 * @param replyTo         the reply address, may be {@code null}
 * @param accentColour    the accent colour of the branding as {@code #rrggbb}
 * @param footer          a footer line of the emails, may be {@code null}
 * @param guildId         the id of the Discord server, may be {@code null} without Discord
 * @param discordChannels the Discord channel ids by purpose, such as {@code welcome}
 * @param inviteRoleIds   the Discord role ids that invitations MAY grant
 * @param inviteMaxAge    the validity of invitations, at most 604800 s
 */
public record SenderProfile(String tenant, String displayName, String emailAddress, String replyTo,
                            String accentColour, String footer, String guildId, Map<String, String> discordChannels,
                            List<String> inviteRoleIds, Duration inviteMaxAge) {
    /** The longest validity of a Discord invitation. */
    public static final Duration MAX_INVITE_AGE = Duration.ofSeconds(604_800);

    public SenderProfile {
        tenant = Texts.requireText(tenant, "tenant");
        displayName = Texts.requireNoControl(Texts.requireText(displayName, "displayName"), "displayName");
        Texts.requireNoControl(emailAddress, "emailAddress");
        Texts.requireNoControl(replyTo, "replyTo");
        accentColour = accentColour == null ? "#1f4e79" : accentColour;
        if (!accentColour.matches("#[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("accentColour must be #rrggbb");
        }
        if (guildId != null) {
            Texts.requireSnowflake(guildId, "guildId");
        }
        discordChannels = discordChannels == null ? Map.of() : Map.copyOf(discordChannels);
        discordChannels.values().forEach(id -> Texts.requireSnowflake(id, "discordChannels"));
        inviteRoleIds = inviteRoleIds == null ? List.of() : List.copyOf(inviteRoleIds);
        inviteRoleIds.forEach(id -> Texts.requireSnowflake(id, "inviteRoleIds"));
        inviteMaxAge = inviteMaxAge == null ? Duration.ofDays(1) : inviteMaxAge;
        if (inviteMaxAge.isNegative() || inviteMaxAge.isZero() || inviteMaxAge.compareTo(MAX_INVITE_AGE) > 0) {
            throw new IllegalArgumentException("inviteMaxAge must be between 1 s and 604800 s");
        }
    }

    /** @return the Discord channel id of the purpose */
    public Optional<String> discordChannel(String purpose) {
        return Optional.ofNullable(discordChannels.get(purpose));
    }
}
