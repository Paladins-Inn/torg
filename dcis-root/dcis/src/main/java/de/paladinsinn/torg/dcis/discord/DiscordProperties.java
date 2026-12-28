/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import de.paladinsinn.torg.core.security.discord.DiscordBotProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration of the Discord bot of the DCIS (ADR-038). The bot is active only when {@code dcis.discord.enabled} is
 * {@code true}, which the profile {@code discord-bot} of the Helm chart sets together with the mounted Discord secrets
 * ({@code discord.bot.*}, ADR-027).
 */
@ConfigurationProperties(prefix = "dcis.discord")
public class DiscordProperties extends DiscordBotProperties {
}
