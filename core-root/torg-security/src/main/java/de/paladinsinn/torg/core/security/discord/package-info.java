/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The inbound Discord adapter shared by the applications with a bot (ADR-038): the interactions endpoint with the
 * signature check and the body limit, the limit of commands per Discord user, the model of the interactions and
 * messages, the client of the Discord REST API, and the registration of the commands. The commands themselves come from
 * the application through {@link de.paladinsinn.torg.core.security.discord.DiscordCommands}. The package depends on no
 * other package of the module.
 */
package de.paladinsinn.torg.core.security.discord;
