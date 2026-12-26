/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.command;

import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import de.paladinsinn.torg.core.security.application.port.in.DiscordIdTakenException;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.LinkCodeInvalidException;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

/**
 * The persistent link of a Discord user to a user profile (ADR-038, ADR-064). The user sends {@code /codex link}
 * with the one-time code of the profile page; torg-security stores the Discord id in the profile and deletes the code.
 * After the link, the bot resolves the Discord user to the profile and registers the DriveThruRPG key stored in the
 * profile, so the user gets the owned content without {@code /codex register}. Users without a linked profile keep the
 * registration in memory ({@link DiscordRegistrationService}).
 *
 * <p>The key goes only to the DriveThruRPG authentication of {@link DiscordRegistrationService}; it is neither stored in
 * the bot nor logged.</p>
 */
@Slf4j
@RequiredArgsConstructor
public class DiscordProfileLinks {
    private final DiscordLink link;
    private final DiscordRegistrationService registration;
    private final DiscordSessionRegistry sessions;

    /**
     * Confirms a one-time code and registers the key of the linked profile.
     *
     * @param discordUserId the Discord user id
     * @param code          the one-time code of the profile page
     * @return the outcome of the link
     */
    public Outcome link(final String discordUserId, final String code) {
        try {
            link.confirm(code.strip(), discordUserId);
        } catch (LinkCodeInvalidException invalid) {
            log.atInfo().addKeyValue("event.action", "discord-link").addKeyValue("event.outcome", "failure")
                    .addKeyValue("reason", "invalid-code").log("Discord link refused");
            return Outcome.INVALID_CODE;
        } catch (DiscordIdTakenException taken) {
            log.atInfo().addKeyValue("event.action", "discord-link").addKeyValue("event.outcome", "failure")
                    .addKeyValue("reason", "taken").log("Discord link refused");
            return Outcome.TAKEN;
        } catch (RuntimeException failure) {
            log.atWarn().addKeyValue("event.action", "discord-link").addKeyValue("event.outcome", "failure")
                    .addKeyValue("reason", "unavailable")
                    .addKeyValue("exceptionClass", failure.getClass().getName()).log("Discord link failed");
            return Outcome.UNAVAILABLE;
        }
        log.atInfo().addKeyValue("event.action", "discord-link").addKeyValue("event.outcome", "success")
                .log("Discord user linked to a user profile");
        sessions.remove(discordUserId);
        ensureRegistered(discordUserId);
        return Outcome.LINKED;
    }

    /**
     * Registers the DriveThruRPG key of the linked, active profile of a Discord user that has no registration in
     * memory. It loads the library, so it runs only in the worker threads of the bot.
     *
     * @param discordUserId the Discord user id
     */
    public void ensureRegistered(final String discordUserId) {
        if (sessions.find(discordUserId).isPresent()) {
            return;
        }
        try {
            storedKey(discordUserId).ifPresent(key -> registration.register(discordUserId, key));
        } catch (RuntimeException failure) {
            log.atWarn().addKeyValue("event.action", "discord-profile-registration")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("Linked user profile not read; the Discord user sees the free content");
        }
    }

    /**
     * @param discordUserId the Discord user id
     * @return whether the Discord user is linked to a user profile
     */
    public boolean linked(final String discordUserId) {
        try {
            return link.findProfile(discordUserId).isPresent();
        } catch (RuntimeException failure) {
            return false;
        }
    }

    private Optional<String> storedKey(final String discordUserId) {
        return link.findProfile(discordUserId).filter(UserProfile::isActive)
                .filter(UserProfile::hasDriveThruRpgApiKey).map(UserProfile::getDriveThruRpgApiKey)
                .filter(key -> !key.isBlank());
    }

    /** The outcome of a link. */
    public enum Outcome {
        /** The Discord user is linked to the profile of the code. */
        LINKED,
        /** The code is unknown, used, or expired. */
        INVALID_CODE,
        /** The Discord user is linked to another profile. */
        TAKEN,
        /** The profiles could not be reached. */
        UNAVAILABLE
    }
}
