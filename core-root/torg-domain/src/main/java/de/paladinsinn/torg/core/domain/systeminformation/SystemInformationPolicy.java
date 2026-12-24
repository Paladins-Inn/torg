/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.systeminformation;

import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Rules of a system information (ADR-059): one Markdown text per configured language, a required text in the default
 * language, a maximum text length, and an end after the start.
 */
@Getter
public class SystemInformationPolicy {
    /** Default maximum length of one text in characters. */
    public static final int DEFAULT_MAX_LENGTH = 5000;

    /** The configured language codes in lower case, the default language first. */
    private final List<String> languages;
    /** The default language code in lower case. */
    private final String defaultLanguage;
    /** The maximum length of one text in characters. */
    private final int maxLength;

    /**
     * @param languages       the configured language codes; the default language is added if it is missing.
     * @param defaultLanguage the default language code, whose text is required.
     * @param maxLength       the maximum length of one text in characters, at least 1.
     */
    // Explicit constructor: it normalises the languages and checks the arguments, which Lombok cannot express.
    public SystemInformationPolicy(final List<String> languages, final String defaultLanguage, final int maxLength) {
        if (defaultLanguage == null || defaultLanguage.isBlank()) {
            throw new IllegalArgumentException("The default language of the system information is missing.");
        }
        if (maxLength < 1) {
            throw new IllegalArgumentException("The maximum text length must be at least 1.");
        }
        this.defaultLanguage = language(defaultLanguage);
        var ordered = new ArrayList<String>();
        ordered.add(this.defaultLanguage);
        for (String language : languages) {
            String normalised = language(language);
            if (!ordered.contains(normalised)) {
                ordered.add(normalised);
            }
        }
        this.languages = List.copyOf(ordered);
        this.maxLength = maxLength;
    }

    /**
     * @param tag a language code or tag, for example {@code de} or {@code en-GB}.
     * @return the ISO 639 language code in lower case, for example {@code en} for {@code en-GB}.
     */
    public static String language(final String tag) {
        return Locale.forLanguageTag(tag.strip().replace('_', '-')).getLanguage();
    }

    /**
     * Normalises the texts of a draft: language codes in lower case, texts stripped, blank texts dropped.
     *
     * @param texts the texts by language, may be {@code null}.
     * @return the normalised texts in the order of the configured languages, unknown languages last.
     */
    public Map<String, String> normalise(final Map<String, String> texts) {
        var found = new LinkedHashMap<String, String>();
        if (texts != null) {
            texts.forEach((key, value) -> {
                if (key != null && !key.isBlank() && value != null && !value.isBlank()) {
                    found.put(language(key), value.strip());
                }
            });
        }
        var ordered = new LinkedHashMap<String, String>();
        languages.stream().filter(found::containsKey).forEach(language -> ordered.put(language, found.get(language)));
        found.forEach(ordered::putIfAbsent);
        return ordered;
    }

    /**
     * @param texts the normalised texts by language.
     * @param start the start of the time window, may be {@code null}.
     * @param end   the end of the time window, may be {@code null}.
     * @return the violations; empty if the message is acceptable.
     */
    public List<SystemInformationViolation> violations(final Map<String, String> texts, final OffsetDateTime start,
                                                       final OffsetDateTime end) {
        var violations = new ArrayList<SystemInformationViolation>();
        if (!texts.containsKey(defaultLanguage)) {
            violations.add(new SystemInformationViolation("texts." + defaultLanguage,
                    SystemInformationViolation.REQUIRED, "The text in the default language is required."));
        }
        texts.forEach((language, text) -> {
            if (!languages.contains(language)) {
                violations.add(new SystemInformationViolation("texts." + language,
                        SystemInformationViolation.UNKNOWN_LANGUAGE, "The language is not configured."));
            } else if (text.length() > maxLength) {
                violations.add(new SystemInformationViolation("texts." + language,
                        SystemInformationViolation.LENGTH, "The text is longer than " + maxLength + " characters."));
            }
        });
        if (start != null && end != null && !end.isAfter(start)) {
            violations.add(new SystemInformationViolation("end", SystemInformationViolation.PERIOD,
                    "The end must be after the start."));
        }
        return List.copyOf(violations);
    }
}
