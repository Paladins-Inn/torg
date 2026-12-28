/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.articles;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * release-please writes the changelog article (ADR-048). Without a version section it puts the first entry above the
 * front matter, and then no article of Core Earth News can be read. The test runs in the build of the release pull
 * request.
 */
class ChangelogArticleTest {
    @Test
    void theFrontMatterStandsAboveTheVersionSections() throws IOException {
        String article = new ClassPathResource("articles/changelog.md").getContentAsString(StandardCharsets.UTF_8);

        assertThat(article).startsWith("---\ntitle: \"Changelog\"\n").containsPattern("(?m)^## \\[\\d+\\.\\d+\\.\\d+]");
        assertThat(article).containsOnlyOnce("\n---\n");
    }
}
