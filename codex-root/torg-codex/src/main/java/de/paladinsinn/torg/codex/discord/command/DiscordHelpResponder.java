/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.command;

import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Embed;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Field;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Message;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Builds the answer of {@code /codex help} from {@code discord/help.properties} (US06).
 */
public final class DiscordHelpResponder {

    private static final String BUNDLE = "discord/help.properties";
    private static final int HELP_COLOR = 0x2980B9;

    private final Embed embed;

    /**
     * @param helpUrl link to the user documentation; blank to omit it
     */
    // Explicit constructor: the embed is built from the help texts, which are no fields.
    public DiscordHelpResponder(final String helpUrl) {
        this(load(BUNDLE), helpUrl);
    }

    // Explicit constructor: the embed is built from the help texts, which are no fields.
    DiscordHelpResponder(final Properties texts, final String helpUrl) {
        List<Field> fields = new ArrayList<>();
        for (int index = 1; texts.containsKey("field." + index + ".name"); index++) {
            fields.add(new Field(texts.getProperty("field." + index + ".name"),
                    texts.getProperty("field." + index + ".value"), false));
        }
        String description = texts.getProperty("description");
        boolean hasLink = helpUrl != null && !helpUrl.isBlank();
        if (hasLink) {
            description = description + "\n\nDocumentation: " + helpUrl.strip();
        }
        this.embed = new Embed(texts.getProperty("title"), hasLink ? helpUrl.strip() : null, description,
                HELP_COLOR, fields, null);
    }

    /**
     * Returns the help message.
     *
     * @param ephemeral whether only the requester sees it
     * @return help message
     */
    public Message help(final boolean ephemeral) {
        return Message.embeds(null, List.of(embed), ephemeral);
    }

    static Properties load(final String resource) {
        try {
            return PropertiesLoaderUtils.loadProperties(new ClassPathResource(resource));
        } catch (IOException failure) {
            throw new UncheckedIOException("Discord help texts are missing: " + resource, failure);
        }
    }
}
