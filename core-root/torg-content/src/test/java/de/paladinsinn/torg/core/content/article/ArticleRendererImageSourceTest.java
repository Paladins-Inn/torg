/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * The sanitizer of the article renderer accepts only images of the shared image function below an optional context
 * path (ADR-042, ADR-054), and it MUST do so without a recursion per path segment.
 */
class ArticleRendererImageSourceTest {
    private static final String ID = "0b1c2d3e-4f50-6172-8394-a5b6c7d8e9f0";

    private final ArticleRenderer renderer = new ArticleRenderer();

    private String render(final String source) {
        return renderer.render("<img src=\"" + source + "\" alt=\"synthetic\">");
    }

    @Test
    void keepsTheImagesOfTheSharedImageFunctionWithAndWithoutContextPath() {
        assertThat(render("/images/" + ID)).contains("src=\"/images/" + ID + "\"");
        assertThat(render("/torg/images/" + ID)).contains("src=\"/torg/images/" + ID + "\"");
        assertThat(render("/a.b/c_d~e-f/g/imagesx/images/" + ID))
                .contains("src=\"/a.b/c_d~e-f/g/imagesx/images/" + ID + "\"");
    }

    @Test
    void dropsEverythingThatIsNoImageOfTheSharedImageFunction() {
        assertThat(render("/images/not-an-id")).doesNotContain("<img");
        assertThat(render("images/" + ID)).doesNotContain("<img");
        assertThat(render("https://example.org/images/" + ID)).doesNotContain("<img");
        assertThat(render("/a b/images/" + ID)).doesNotContain("<img");
        assertThat(render("/images/" + ID + "/more")).doesNotContain("<img");
        assertThat(render("//images/" + ID)).doesNotContain("<img");
    }

    @Test
    void aContextPathWithTheSegmentImagesIsNoLocalImage() {
        assertThat(render("/images/images/" + ID)).doesNotContain("<img");
    }

    @Test
    void aLongPathNeitherOverflowsTheStackNorTakesLong() {
        String path = "/a".repeat(10_000);

        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
            assertThat(render(path + "/images/" + ID)).contains("<img");
            assertThat(render(path + "/images/x")).doesNotContain("<img");
            assertThat(render(path)).doesNotContain("<img");
        });
    }
}
