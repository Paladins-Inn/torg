/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import org.springframework.context.MessageSource;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * The texts of the replies and of the command definition, read from the bundle {@code i18n/discord} (ADR-044). The
 * language is the language that Discord sends with the interaction; an unknown or missing language gives the base
 * bundle in British English.
 */
public class DiscordReplies {
    /** Base name of the bundle. */
    static final String BUNDLE = "i18n/discord";
    /** The languages of the DCIS besides the base bundle. */
    static final List<Locale> LANGUAGES = List.of(Locale.GERMAN, Locale.FRENCH,
            Locale.forLanguageTag("es"));

    private final MessageSource messages;

    /**
     * @param messages the source of the texts.
     */
    public DiscordReplies(final MessageSource messages) {
        this.messages = messages;
    }

    /**
     * @return the replies that read the bundle {@code i18n/discord}.
     */
    public static DiscordReplies fromBundle() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename(BUNDLE);
        source.setDefaultEncoding(StandardCharsets.UTF_8.name());
        // The language of the server never leaks into the replies.
        source.setFallbackToSystemLocale(false);
        return new DiscordReplies(source);
    }

    /**
     * @param key    the key of the text.
     * @param locale the language tag that Discord sent, for example {@code de} or {@code en-US}; may be {@code null}.
     * @return the text in the language, or in the base language if the language is missing or unknown.
     */
    public String message(final String key, final String locale) {
        Locale language = locale == null || locale.isBlank() ? Locale.ROOT : Locale.forLanguageTag(locale.strip());
        return messages.getMessage(key, null, language);
    }
}
