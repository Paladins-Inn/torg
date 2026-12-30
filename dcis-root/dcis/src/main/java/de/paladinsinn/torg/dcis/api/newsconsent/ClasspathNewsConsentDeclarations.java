/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.newsconsent;

import de.paladinsinn.torg.dcis.application.port.out.NewsConsentDeclarationPort;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentDeclaration;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The texts of the declaration of the consent to the naming of an operative (ADR-041), one file per version and
 * language below {@value #DIRECTORY}: paragraphs of plain text with an empty line between them; lines that start with
 * {@code #} are comments. The privacy policy holds the same text of the present version. A file never changes, because
 * evidences name its version: a new text gets a new version at the end of {@link #VERSIONS}, and the old files stay.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public class ClasspathNewsConsentDeclarations implements NewsConsentDeclarationPort {
    /** The versions, each the date of its text, the present one last. */
    public static final List<String> VERSIONS = List.of("2026-12-28", "2026-12-29", "2026-12-31");
    /** The languages of every version, the languages of the UI (ADR-044). */
    public static final List<String> LANGUAGES = List.of("en", "de", "fr", "es");
    /** The directory of the texts on the class path. */
    static final String DIRECTORY = "/dcis/news-consent/";
    /** One or more lines without text; possessive, so the search needs no backtracking. */
    private static final Pattern EMPTY_LINES = Pattern.compile("\\n(?:[^\\S\\n]*+\\n)++");

    private final Map<String, NewsConsentDeclaration> texts = new LinkedHashMap<>();
    private final String present;

    /** Reads all texts of {@link #VERSIONS}. */
    // Explicit constructor: it delegates with the shipped versions.
    public ClasspathNewsConsentDeclarations() {
        this(VERSIONS);
    }

    /**
     * @param versions the versions to read, the present one last.
     */
    // Explicit constructor: it reads the texts, so a missing file stops the start.
    ClasspathNewsConsentDeclarations(final List<String> versions) {
        present = versions.getLast();
        versions.forEach(version -> LANGUAGES.forEach(
                language -> texts.put(key(version, language), read(version, language))));
    }

    @Override
    public String presentVersion() {
        return present;
    }

    @Override
    public Optional<NewsConsentDeclaration> find(final String version, final String language) {
        return Optional.ofNullable(texts.get(key(version, language)));
    }

    private static String key(final String version, final String language) {
        return version + "." + language;
    }

    private static NewsConsentDeclaration read(final String version, final String language) {
        String file = DIRECTORY + key(version, language) + ".txt";
        InputStream input = ClasspathNewsConsentDeclarations.class.getResourceAsStream(file);
        if (input == null) {
            throw new IllegalStateException("The declaration " + file + " is missing.");
        }
        return new NewsConsentDeclaration(version, language, paragraphs(input));
    }

    /**
     * @param input the file; the method closes it.
     * @return the paragraphs of its text, each in one line.
     */
    static List<String> paragraphs(final InputStream input) {
        try (input) {
            String text = new String(input.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)^#.*\\R", "");
            return Arrays.stream(EMPTY_LINES.split(text.strip()))
                    .map(paragraph -> paragraph.lines().map(String::strip).collect(Collectors.joining(" "))).toList();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
