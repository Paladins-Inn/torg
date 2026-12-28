/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.web.client.RestClientException;

/**
 * Registers the slash commands of the application with Discord once the application is ready (ADR-038). The registration
 * replaces all global commands of the Discord application. A failure is logged and does not stop the application; the
 * bot keeps its previous commands (RE02).
 */
@Slf4j
@RequiredArgsConstructor
public class DiscordCommandRegistrar {
    private final DiscordMessagingPort messaging;
    private final DiscordCommands commands;
    private final DiscordBotProperties properties;

    /** Sends the definitions of the commands to Discord, unless {@code register-commands} is {@code false}. */
    @EventListener(ApplicationReadyEvent.class)
    public void registerOnStartup() {
        if (!properties.isRegisterCommands()) {
            return;
        }
        try {
            messaging.registerCommands(commands.definitions());
            log.atInfo().addKeyValue("event.action", "discord-commands-registered").log("Discord commands registered");
        } catch (RestClientException failure) {
            // Neither the token nor the URL is logged.
            log.atWarn().addKeyValue("event.action", "discord-commands-registration-failed")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("Discord command registration failed; the bot keeps its previous commands");
        }
    }
}
