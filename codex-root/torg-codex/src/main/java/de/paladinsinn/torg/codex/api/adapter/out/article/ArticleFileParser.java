/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.adapter.out.article;

import de.paladinsinn.torg.codex.domain.model.Article;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

import java.util.Map;
import java.util.UUID;

/**
 * Parses an article file (ADR-045): a YAML front matter between two {@code ---} lines, followed by the raw markup
 * body. The front matter carries the stable {@code id} (a UUID) and the displayed {@code title}; it is removed from the
 * text, so the markup pipeline never sees it.
 *
 * <pre>
 * ---
 * id: b3a08d46-d21c-48f4-a733-db747f9051f3
 * title: "Changelog"
 * ---
 * ## Version 1.3.1
 * </pre>
 */
public final class ArticleFileParser {
    private static final String DELIMITER = "---";

    private ArticleFileParser() {
    }

    /**
     * Parses one article file.
     *
     * @param slug   the reader slug, i.e. the file name without extension
     * @param source the file content
     * @return the article with the body after the front matter as text
     * @throws IllegalArgumentException if the front matter is missing or malformed, or lacks a valid id or title
     */
    public static Article parse(final String slug, final String source) {
        String normalized = source.replace("\r\n", "\n");
        if (!normalized.startsWith(DELIMITER + "\n")) {
            throw invalid(slug, "starts without a front matter ('---')");
        }
        int end = normalized.indexOf("\n" + DELIMITER, DELIMITER.length());
        int bodyStart = end + DELIMITER.length() + 1;
        if (end < 0 || (bodyStart < normalized.length() && normalized.charAt(bodyStart) != '\n')) {
            throw invalid(slug, "has an unclosed front matter");
        }
        Map<String, Object> header = header(slug, normalized.substring(DELIMITER.length() + 1, end + 1));
        String body = bodyStart < normalized.length() ? normalized.substring(bodyStart + 1) : "";
        return new Article(id(slug, header.get("id")), slug, title(slug, header.get("title")),
                body.startsWith("\n") ? body.substring(1) : body);
    }

    private static Map<String, Object> header(final String slug, final String yaml) {
        Object loaded;
        try {
            loaded = new Yaml(new SafeConstructor(new LoaderOptions())).load(yaml);
        } catch (YAMLException e) {
            throw new IllegalArgumentException("Article '" + slug + "' has an invalid front matter: " + e.getMessage(), e);
        }
        if (!(loaded instanceof Map<?, ?> map)) {
            throw invalid(slug, "has a front matter that is no YAML mapping");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> header = (Map<String, Object>) map;
        return header;
    }

    private static UUID id(final String slug, final Object value) {
        if (value == null) {
            throw invalid(slug, "has no 'id'");
        }
        try {
            return UUID.fromString(value.toString());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Article '" + slug + "' has an invalid 'id': " + value, e);
        }
    }

    private static String title(final String slug, final Object value) {
        if (value == null || value.toString().isBlank()) {
            throw invalid(slug, "has no 'title'");
        }
        return value.toString().strip();
    }

    private static IllegalArgumentException invalid(final String slug, final String problem) {
        return new IllegalArgumentException("Article '" + slug + "' " + problem + ".");
    }
}
