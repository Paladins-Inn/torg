/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registers the slash command {@code /link} with Discord once the application is ready (ADR-038). The registration
 * replaces all global commands of the Discord application of this deployment, so the application has no other
 * command. A failure is logged and does not stop the application; the application keeps its previous commands.
 */
@Slf4j
@RequiredArgsConstructor
public class DiscordCommandRegistrar {
    private static final int CHAT_INPUT = 1;
    private static final int STRING = 3;

    private final RestClient restClient;
    private final String applicationId;
    private final String botToken;
    private final DiscordReplies replies;

    /** Sends the definition of the command to Discord. */
    @EventListener(ApplicationReadyEvent.class)
    public void registerOnStartup() {
        try {
            restClient.put()
                    .uri("/applications/{applicationId}/commands", applicationId)
                    .header(HttpHeaders.AUTHORIZATION, "Bot " + botToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(commands())
                    .retrieve()
                    .toBodilessEntity();
            log.atInfo().addKeyValue("event.action", "discord-commands-registered").log("Discord command registered");
        } catch (RestClientException failure) {
            // Neither the token nor the URL is logged.
            log.atWarn().addKeyValue("event.action", "discord-commands-registration-failed")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("Discord command registration failed; the bot keeps its previous commands");
        }
    }

    /**
     * @return the definition of the command <code>/link &lt;code&gt;</code> with its descriptions in every language.
     */
    List<Map<String, Object>> commands() {
        Map<String, Object> code = new LinkedHashMap<>();
        code.put("name", DiscordInteractionDispatcher.OPTION_CODE);
        code.put("type", STRING);
        code.put("description", replies.message("discord.command.option.code", null));
        code.put("description_localizations", localized("discord.command.option.code"));
        code.put("required", true);

        Map<String, Object> command = new LinkedHashMap<>();
        command.put("name", DiscordInteractionDispatcher.COMMAND);
        command.put("type", CHAT_INPUT);
        command.put("description", replies.message("discord.command.description", null));
        command.put("description_localizations", localized("discord.command.description"));
        // Installed in a server or by a user; usable in servers, in direct messages with the bot, and in private chats.
        command.put("integration_types", List.of(0, 1));
        command.put("contexts", List.of(0, 1, 2));
        command.put("options", List.of(code));
        return List.of(command);
    }

    private Map<String, String> localized(final String key) {
        Map<String, String> texts = new LinkedHashMap<>();
        for (Locale language : DiscordReplies.LANGUAGES) {
            String text = replies.message(key, language.toLanguageTag());
            for (String discordLocale : discordLocales(language)) {
                texts.put(discordLocale, text);
            }
        }
        return texts;
    }

    /**
     * Discord accepts only the locales of its own list in {@code description_localizations} and refuses the whole
     * definition with 400 for any other key: German and French are {@code de} and {@code fr}, Spanish exists only as
     * {@code es-ES} (Spain) and {@code es-419} (Latin America).
     *
     * @param language a language of the replies.
     * @return the Discord locales that get the text of this language.
     */
    static List<String> discordLocales(final Locale language) {
        if ("es".equals(language.getLanguage())) {
            return List.of("es-ES", "es-419");
        }
        return List.of(language.getLanguage());
    }
}
