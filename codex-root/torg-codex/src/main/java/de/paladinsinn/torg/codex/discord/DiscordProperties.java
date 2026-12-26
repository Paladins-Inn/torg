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

    /** Default lifetime of a registration in hours; matches the DriveThruRPG library cache. */
    private static final int DEFAULT_SESSION_TTL_HOURS = 12;
    /** Default maximum number of commands per Discord user and minute (TR-005). */
    private static final int DEFAULT_COMMANDS_PER_MINUTE = 10;
    /** Default maximum age of an interaction timestamp in minutes (SE06). */
    private static final int DEFAULT_MAX_TIMESTAMP_AGE_MINUTES = 5;
    /** Default number of worker threads processing deferred interactions. */
    private static final int DEFAULT_WORKER_THREADS = 4;
    /** Default capacity of the worker queue. */
    private static final int DEFAULT_WORKER_QUEUE_CAPACITY = 100;

    private static final int DEFAULT_MAX_BODY_BYTES = 64 * 1024;

    /** Versioned base URL of the Discord REST API. */
    private String apiBaseUrl = "https://discord.com/api/v10";

    /** Public base URL of the web reader, used for absolute links in cards (no trailing slash). */
    private String publicBaseUrl = "";

    /** Link to the user documentation shown by {@code /codex help}. */
    private String helpUrl = "";

    /** Whether {@code /codex show} posts the front side of a card publicly in guild channels (SE08). */
    private boolean publicChannelCards = true;

    /** Lifetime of a registration in memory; matches the DriveThruRPG library cache. */
    private Duration sessionTtl = Duration.ofHours(DEFAULT_SESSION_TTL_HOURS);

    /** Maximum number of commands per Discord user and minute (TR-005). */
    private int commandsPerMinute = DEFAULT_COMMANDS_PER_MINUTE;

    /** Maximum age of an interaction timestamp before it is rejected as a replay (SE06). */
    private Duration maxTimestampAge = Duration.ofMinutes(DEFAULT_MAX_TIMESTAMP_AGE_MINUTES);

    /** Registers the slash commands with Discord when the application is ready. */
    private boolean registerCommands = true;

    /** Maximum size of a request body; larger requests answer 413 before they are read or verified (CWE-770). */
    private int maxBodyBytes = DEFAULT_MAX_BODY_BYTES;

    /** Number of worker threads processing deferred interactions. */
    private int workerThreads = DEFAULT_WORKER_THREADS;

    /** Capacity of the worker queue; further interactions are rejected while it is full. */
    private int workerQueueCapacity = DEFAULT_WORKER_QUEUE_CAPACITY;
}
