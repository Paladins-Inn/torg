/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.command;

import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruPublicationOwner;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;

/**
 * Registers the DriveThruRPG API key of a Discord user (ADR-038, SE07).
 *
 * <p>The key is handed once to the existing {@link AuthenticationManager}. Only the resulting authentication is
 * kept; it carries the key-free session copy of the DriveThruRPG token. The key itself is neither stored nor
 * logged.</p>
 */
@Slf4j
public final class DiscordRegistrationService {

    private final AuthenticationManager authenticationManager;
    private final DiscordSessionRegistry sessions;

    /**
     * @param authenticationManager DriveThruRPG authentication manager
     * @param sessions              registrations of Discord users
     */
    public DiscordRegistrationService(final AuthenticationManager authenticationManager,
                                      final DiscordSessionRegistry sessions) {
        this.authenticationManager = authenticationManager;
        this.sessions = sessions;
    }

    /**
     * Validates the key, loads the library and stores the registration.
     *
     * @param discordUserId Discord user id
     * @param apiKey        DriveThruRPG API key
     * @return outcome of the registration
     */
    public Outcome register(final String discordUserId, final String apiKey) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    ApiKeyAuthenticationToken.unauthenticated(apiKey.strip()));
            sessions.register(discordUserId, authentication);
            int owned = authentication.getPrincipal() instanceof DriveThruPublicationOwner owner
                    ? owner.ownedCodexIds().size()
                    : 0;
            log.atInfo().addKeyValue("event.action", "discord-registration")
                    .addKeyValue("event.outcome", "success").log("Discord user registered");
            return new Outcome.Registered(owned);
        } catch (BadCredentialsException rejected) {
            log.atInfo().addKeyValue("event.action", "discord-registration")
                    .addKeyValue("event.outcome", "failure").addKeyValue("reason", "invalid-api-key")
                    .log("Discord registration rejected");
            return new Outcome.InvalidKey();
        } catch (RuntimeException failure) {
            log.atWarn().addKeyValue("event.action", "discord-registration")
                    .addKeyValue("event.outcome", "failure").addKeyValue("reason", "unavailable")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("Discord registration failed");
            return new Outcome.Unavailable();
        }
    }

    /** Outcome of a registration. */
    public sealed interface Outcome {

        /**
         * The key is valid; {@code ownedPublications} publications of the codex are unlocked.
         *
         * @param ownedPublications the number of unlocked publications of the codex
         */
        record Registered(int ownedPublications) implements Outcome {
        }

        /** DriveThruRPG rejected the key. */
        record InvalidKey() implements Outcome {
        }

        /** DriveThruRPG or the library load failed. */
        record Unavailable() implements Outcome {
        }
    }
}
