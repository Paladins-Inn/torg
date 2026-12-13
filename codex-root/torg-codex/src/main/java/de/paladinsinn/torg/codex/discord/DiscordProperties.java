/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration of the Discord interactions adapter (ADR-038). The adapter is only active when {@link #enabled} is
 * {@code true}, which the {@code discord} profile sets together with the mounted Discord secrets.
 */
@ConfigurationProperties(prefix = "torg.codex.discord")
@Getter
@Setter
public class DiscordProperties {

    /** Activates the adapter; without it {@code /discord/interactions} answers 404. */
    private boolean enabled;

    /** Application (client) id of the Discord application. */
    private String applicationId = "";

    /** Hex-encoded Ed25519 public key of the Discord application, used to verify every interaction. */
    private String publicKey = "";

    /** Bot token used for command registration; never logged. */
    private String botToken = "";

    /** Versioned base URL of the Discord REST API. */
    private String apiBaseUrl = "https://discord.com/api/v10";

    /** Public base URL of the web reader, used for absolute links in cards (no trailing slash). */
    private String publicBaseUrl = "";

    /** Link to the user documentation shown by {@code /codex help}. */
    private String helpUrl = "";

    /** Whether {@code /codex show} posts the front side of a card publicly in guild channels (SE08). */
    private boolean publicChannelCards = true;

    /** Lifetime of a registration in memory; matches the DriveThruRPG library cache. */
    private Duration sessionTtl = Duration.ofHours(12);

    /** Maximum number of commands per Discord user and minute (TR-005). */
    private int commandsPerMinute = 10;

    /** Maximum age of an interaction timestamp before it is rejected as a replay (SE06). */
    private Duration maxTimestampAge = Duration.ofMinutes(5);

    /** Registers the slash commands with Discord when the application is ready. */
    private boolean registerCommands = true;

    /** Number of worker threads processing deferred interactions. */
    private int workerThreads = 4;

    /** Capacity of the worker queue; further interactions are rejected while it is full. */
    private int workerQueueCapacity = 100;
}
