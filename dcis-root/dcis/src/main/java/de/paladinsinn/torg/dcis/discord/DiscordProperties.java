/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration of the Discord interactions endpoint of the DCIS (ADR-038). The endpoint is active only when
 * {@link #enabled} is {@code true}, which the profile {@code discord-bot} of the Helm chart sets together with the
 * mounted Discord secrets ({@code discord.bot.*}, ADR-027).
 */
@ConfigurationProperties(prefix = "dcis.discord")
@Getter
@Setter
public class DiscordProperties {
    private static final int DEFAULT_MAX_TIMESTAMP_AGE_MINUTES = 5;
    private static final int DEFAULT_COMMANDS_PER_MINUTE = 10;
    private static final int DEFAULT_MAX_BODY_BYTES = 64 * 1024;

    /** Activates the endpoint; without it {@code /discord/interactions} answers 404. */
    private boolean enabled;

    /** Application (client) id of the Discord application of this deployment. */
    private String applicationId = "";

    /** Hex-encoded Ed25519 public key of the Discord application, used to verify every interaction. */
    private String publicKey = "";

    /** Bot token used for the registration of the command; never logged. */
    private String botToken = "";

    /** Versioned base URL of the Discord REST API. */
    private String apiBaseUrl = "https://discord.com/api/v10";

    /** Maximum age of an interaction timestamp before it is rejected as a replay. */
    private Duration maxTimestampAge = Duration.ofMinutes(DEFAULT_MAX_TIMESTAMP_AGE_MINUTES);

    /** Registers the slash command with Discord when the application is ready. */
    private boolean registerCommands = true;

    /** Maximum size of a request body; larger requests answer 413 before they are read or verified (CWE-770). */
    private int maxBodyBytes = DEFAULT_MAX_BODY_BYTES;

    /** Maximum number of commands per Discord user and minute; it limits guessing of link codes. */
    private int commandsPerMinute = DEFAULT_COMMANDS_PER_MINUTE;
}
