/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import gg.jte.support.LocalizationSupport;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;

/**
 * Translates UI texts for JTE templates ({@code ${t.localize("key")}}) and Java code, using the locale of the
 * current request ({@link LocaleContextHolder}). Placeholders are {@code {0}}, {@code {1}}, ... exactly as in
 * {@link LocalizationSupport}; no {@link java.text.MessageFormat} quoting rules apply.
 * <p>
 * {@link #forLocale(Locale)} gives a localizer with an explicit locale for work without a request, such as a
 * notification that a worker thread renders in the language of its recipient (ADR-044, ADR-055).
 */
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class MessageLocalizer implements LocalizationSupport {
    /** Marks a missing message without depending on {@code useCodeAsDefaultMessage}. */
    private static final String MISSING = "\u0000missing\u0000";

    private final MessageSource messages;
    private final TorgI18nProperties properties;
    /** The explicit locale; {@code null} means the locale of the current request. */
    private final Locale explicitLocale;

    // Explicit constructor: public overload that delegates without an explicit locale; Lombok generates the private constructor.
    public MessageLocalizer(MessageSource messages, TorgI18nProperties properties) {
        this(messages, properties, null);
    }

    /**
     * @param locale the wanted locale, for example the locale of a recipient; {@code null} means the default
     * @return a localizer that always uses the supported locale that best matches {@code locale} (the default locale
     *         if none matches), independent of the current request and thread
     */
    public MessageLocalizer forLocale(Locale locale) {
        var supported = locale == null
                ? Optional.<Locale>empty()
                : LocaleMatcher.match(locale.toLanguageTag(), properties.getSupportedLocales());
        return new MessageLocalizer(messages, properties, supported.orElse(properties.getDefaultLocale()));
    }

    /** @return the raw message of the key in the current language; the key itself if there is none */
    @Override
    public String lookup(String key) {
        return messages.getMessage(key, null, key, locale());
    }

    /** @return the message with its {@code {n}} placeholders replaced; missing or {@code null} arguments become empty */
    public String text(String key, Object... args) {
        var matcher = pattern.matcher(lookup(key));
        var result = new StringBuilder();
        while (matcher.find()) {
            var index = Integer.parseInt(matcher.group(1));
            var value = index < args.length && args[index] != null ? args[index].toString() : "";
            matcher.appendReplacement(result, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * Display name of a slug: the message {@code <type>.<slug>} or, if it is missing, the humanized slug.
     */
    public String label(String type, String slug) {
        var message = messages.getMessage(type + "." + slug, null, MISSING, locale());
        return MISSING.equals(message) ? SlugLabels.humanize(slug) : message;
    }

    /**
     * @return the date and time in {@link FormatStyle#MEDIUM} of the current language and the default zone
     *         {@code torg.i18n.time-zone}; the web UI uses {@code UserTime} to show times in the zone of the user
     */
    public String date(OffsetDateTime value) {
        if (value == null) {
            return "";
        }
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(locale())
                .format(value.atZoneSameInstant(properties.getTimeZone()));
    }

    /** @return the explicit locale of a localizer from {@link #forLocale(Locale)}, else that of the current request */
    public Locale locale() {
        return explicitLocale != null ? explicitLocale : LocaleContextHolder.getLocale();
    }

    /** @return the language tag of the current language, for {@code <html lang>} */
    public String languageTag() {
        return locale().toLanguageTag();
    }

    public List<Locale> supportedLocales() {
        return List.copyOf(properties.getSupportedLocales());
    }

    /** @return the name of the language in that language itself, capitalised ("Deutsch", "Español") */
    public String languageName(Locale language) {
        var name = language.getDisplayLanguage(language);
        return name.isEmpty() ? name : name.substring(0, 1).toUpperCase(language) + name.substring(1);
    }
}
