/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import lombok.RequiredArgsConstructor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The definition of the slash command <code>/link &lt;code&gt;</code>, the only command of the DCIS bot (ADR-038).
 * {@code torg-security} registers it with Discord once the application is ready.
 */
@RequiredArgsConstructor
public class DiscordLinkCommand {
    /** The name of the slash command. */
    public static final String COMMAND = "link";
    /** The name of the option with the one-time code. */
    public static final String OPTION_CODE = "code";

    private static final int CHAT_INPUT = 1;
    private static final int STRING = 3;

    private final DiscordReplies replies;

    /**
     * @return the definition of the command <code>/link &lt;code&gt;</code> with its descriptions in every language.
     */
    public List<Map<String, Object>> definitions() {
        Map<String, Object> code = new LinkedHashMap<>();
        code.put("name", OPTION_CODE);
        code.put("type", STRING);
        code.put("description", replies.message("discord.command.option.code", null));
        code.put("description_localizations", localized("discord.command.option.code"));
        code.put("required", true);

        Map<String, Object> command = new LinkedHashMap<>();
        command.put("name", COMMAND);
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
