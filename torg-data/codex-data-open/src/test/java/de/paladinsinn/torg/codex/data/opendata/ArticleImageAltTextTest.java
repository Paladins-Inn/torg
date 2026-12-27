/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.opendata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Check of the open articles (A11Y-25, WCAG 1.1.1): every {@code img} element has an {@code alt} attribute, an empty
 * one for a filler image.
 */
class ArticleImageAltTextTest {
    private static final Path ARTICLES = Path.of("src", "main", "resources", "articles");
    private static final Pattern IMG = Pattern.compile("<img\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ALT = Pattern.compile("\\salt=\"[^\"]*\"", Pattern.CASE_INSENSITIVE);

    @Test
    @DisplayName("every image of the open articles has an alt attribute")
    void everyImageHasAnAltAttribute() throws IOException {
        List<Path> files;
        try (var list = Files.list(ARTICLES)) {
            files = list.filter(path -> path.getFileName().toString().endsWith(".md")).toList();
        }
        assertThat(files).isNotEmpty();

        for (Path file : files) {
            Matcher matcher = IMG.matcher(Files.readString(file, StandardCharsets.UTF_8));
            while (matcher.find()) {
                assertThat(ALT.matcher(matcher.group()).find()).as("alt of %s in %s", matcher.group(), file).isTrue();
            }
        }
    }
}
