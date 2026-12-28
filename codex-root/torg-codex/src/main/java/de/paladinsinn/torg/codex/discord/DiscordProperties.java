/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import de.paladinsinn.torg.core.security.discord.DiscordBotProperties;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration of the Discord bot of the Torg Codex (ADR-038): the common part of torg-security and the settings of the
 * commands. The bot is only active when {@code torg.codex.discord.enabled} is {@code true}, which the profile
 * {@code discord-bot} sets together with the mounted Discord secrets.
 */
@ConfigurationProperties(prefix = "torg.codex.discord")
@Getter
@Setter
public class DiscordProperties extends DiscordBotProperties {

    /** Default lifetime of a registration in hours; matches the DriveThruRPG library cache. */
    private static final int DEFAULT_SESSION_TTL_HOURS = 12;
    /** Default number of worker threads processing deferred interactions. */
    private static final int DEFAULT_WORKER_THREADS = 4;
    /** Default capacity of the worker queue. */
    private static final int DEFAULT_WORKER_QUEUE_CAPACITY = 100;

    /** Public base URL of the web reader, used for absolute links in cards (no trailing slash). */
    private String publicBaseUrl = "";

    /** Link to the user documentation shown by {@code /codex help}. */
    private String helpUrl = "";

    /** Whether {@code /codex show} posts the front side of a card publicly in guild channels (SE08). */
    private boolean publicChannelCards = true;

    /** Lifetime of a registration in memory; matches the DriveThruRPG library cache. */
    private Duration sessionTtl = Duration.ofHours(DEFAULT_SESSION_TTL_HOURS);

    /** Number of worker threads processing deferred interactions. */
    private int workerThreads = DEFAULT_WORKER_THREADS;

    /** Capacity of the worker queue; further interactions are rejected while it is full. */
    private int workerQueueCapacity = DEFAULT_WORKER_QUEUE_CAPACITY;
}
