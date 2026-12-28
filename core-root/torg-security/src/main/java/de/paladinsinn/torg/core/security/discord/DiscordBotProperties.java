/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import lombok.Getter;
import lombok.Setter;

import java.time.Duration;

/**
 * The common configuration of the Discord bot of an application (ADR-038). An application binds it to properties of its
 * own: a subclass with {@code @ConfigurationProperties}, registered as a bean only if the bot is configured. The bean
 * switches the interactions endpoint on.
 */
@Getter
@Setter
public class DiscordBotProperties {
    private static final int DEFAULT_MAX_TIMESTAMP_AGE_MINUTES = 5;
    private static final int DEFAULT_COMMANDS_PER_MINUTE = 10;
    private static final int DEFAULT_MAX_BODY_BYTES = 64 * 1024;

    /** Activates the endpoint; without it {@code /discord/interactions} answers 404. */
    private boolean enabled;

    /** Application (client) id of the Discord application. */
    private String applicationId = "";

    /** Hex-encoded Ed25519 public key of the Discord application, used to verify every interaction. */
    private String publicKey = "";

    /** Bot token used for the registration of the commands; never logged. */
    private String botToken = "";

    /** Versioned base URL of the Discord REST API. */
    private String apiBaseUrl = "https://discord.com/api/v10";

    /** Maximum age of an interaction timestamp before it is rejected as a replay (SE06). */
    private Duration maxTimestampAge = Duration.ofMinutes(DEFAULT_MAX_TIMESTAMP_AGE_MINUTES);

    /** Registers the slash commands with Discord when the application is ready. */
    private boolean registerCommands = true;

    /** Maximum size of a request body; larger requests answer 413 before they are read or verified (CWE-770). */
    private int maxBodyBytes = DEFAULT_MAX_BODY_BYTES;

    /** Maximum number of commands per Discord user and minute (TR-005); it also limits guessing of link codes. */
    private int commandsPerMinute = DEFAULT_COMMANDS_PER_MINUTE;
}
