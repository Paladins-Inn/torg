/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** The aspect ratios of the uses of an image are those of the style sheet, so an external image has the same box. */
class ImageUseTest {
    @Test
    void theAspectRatiosAreThoseOfTheStyleSheet() throws IOException {
        String css = Files.readString(Path.of("src", "main", "resources", "static", "themes", "dcis", "dcis.css"));

        assertThat(css).containsPattern("\\.dcis-portrait-thumb \\{\\s*aspect-ratio: 4 / 3;")
                .containsPattern("\\.dcis-portrait-large \\{\\s*aspect-ratio: 3 / 4;")
                .containsPattern("\\.dcis-tile-image \\{\\s*aspect-ratio: 16 / 9;")
                .contains("max-width: calc(16rem * 16 / 9);", "max-width: calc(12rem * 16 / 9);");
        assertThat(ImageUse.PORTRAIT_TILE.aspect()).isEqualTo(4.0 / 3);
        assertThat(ImageUse.PORTRAIT.aspect()).isEqualTo(3.0 / 4);
        assertThat(ImageUse.TILE.aspect()).isEqualTo(16.0 / 9);
        assertThat(ImageUse.TITLE.aspect()).isEqualTo(16.0 / 9);
        assertThat(ImageUse.SYMBOL.aspect()).isEqualTo(16.0 / 9);
    }
}
