/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import de.paladinsinn.torg.core.notifications.api.SenderProfiles;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;

/**
 * Creates and revokes invitations through {@code POST /channels/{id}/invites} and {@code DELETE /invites/{code}}
 * (I2, ADR-055). Each invitation is unique, valid for one use, and valid for the {@code inviteMaxAge} of the sender
 * profile. Logs and events never contain the invitation code.
 */
@Slf4j
public class DiscordInviteService implements DiscordInviteCommand {
    /** The base of the invitation links. */
    static final String INVITE_URL = "https://discord.gg/";

    private final DiscordClient client;
    private final SenderProfiles profiles;
    private final InviteRateLimiter limiter;
    private final InviteAuditListener audit;
    private final Clock clock;

    public DiscordInviteService(DiscordClient client, SenderProfiles profiles, InviteRateLimiter limiter,
                                InviteAuditListener audit, Clock clock) {
        this.client = client;
        this.profiles = profiles;
        this.limiter = limiter;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public DiscordInvite create(InviteRequest request) {
        var profile = profiles.find(request.tenant())
                .orElseThrow(() -> new IllegalArgumentException("Unknown tenant"));
        var channelId = profile.discordChannel(request.purpose())
                .orElseThrow(() -> new IllegalArgumentException("No Discord channel for the purpose"));
        limiter.acquire(request.tenant(), request.callerId());

        var body = new LinkedHashMap<String, Object>();
        body.put("max_age", profile.inviteMaxAge().toSeconds());
        body.put("max_uses", 1);
        body.put("unique", true);
        body.put("temporary", false);
        request.targetUserId().ifPresent(id -> body.put("target_user_ids", List.of(id)));
        var rolesGranted = request.grantRoles() && !profile.inviteRoleIds().isEmpty();
        if (rolesGranted) {
            body.put("role_ids", profile.inviteRoleIds());
        }
        var response = client.createInvite(channelId, body);
        var code = response.field("code").filter(value -> value.matches("[A-Za-z0-9-]{2,64}"));
        if (!response.ok() || code.isEmpty()) {
            throw new DiscordInviteException(reason(response));
        }
        var expiresAt = clock.instant().plus(profile.inviteMaxAge());
        audit.onAudit(new DiscordInviteCreated(UUID.randomUUID(), request.tenant(), request.purpose(),
                request.callerId(), request.subjectReference(), request.targetUserId().isPresent(), rolesGranted,
                expiresAt));
        log.atInfo().addKeyValue("tenant", request.tenant()).addKeyValue("purpose", request.purpose())
                .log("Discord invitation created");
        return new DiscordInvite(code.get(), INVITE_URL + code.get(), expiresAt);
    }

    @Override
    public void revoke(String tenant, String callerId, String code) {
        var profile = profiles.find(tenant).orElseThrow(() -> new IllegalArgumentException("Unknown tenant"));
        limiter.acquire(tenant, callerId);
        var invite = client.getInvite(code);
        if (invite.ok()) {
            // Bind the code to the tenant: its server and one of its configured channels.
            var guild = invite.field("guild", "id");
            var channel = invite.field("channel", "id");
            if (guild.isEmpty() || !guild.get().equals(profile.guildId()) || channel.isEmpty()
                    || !profile.discordChannels().containsValue(channel.get())) {
                log.atWarn().addKeyValue("tenant", tenant).log("Revocation of a foreign Discord invitation refused");
                throw new DiscordInviteException("discord-foreign-invite");
            }
            var response = client.deleteInvite(code);
            if (!response.ok() && response.status() != HttpStatus.NOT_FOUND.value()) {
                throw new DiscordInviteException(reason(response));
            }
        } else if (invite.status() != HttpStatus.NOT_FOUND.value()) {
            throw new DiscordInviteException(reason(invite));
        }
        audit.onAudit(new DiscordInviteRevoked(UUID.randomUUID(), tenant, callerId, clock.instant()));
        log.atInfo().addKeyValue("tenant", tenant).log("Discord invitation revoked");
    }

    private static String reason(DiscordResponse response) {
        if (response.status() == DiscordResponse.UNREACHABLE) {
            return "discord-unreachable";
        }
        return "discord-" + response.field("code").filter(value -> value.matches("\\d+"))
                .orElse(String.valueOf(response.status()));
    }
}
