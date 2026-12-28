/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The images of a page without the framings of the image function (ADR-042) show as they are. */
class FrameImagesTest {
    private final Frame frame = new Frame(null, "/ctx", "f", null, List.of(), List.of(), false, false, null, null, "/",
            List.of());

    @Test
    void anUploadedImageGetsTheContextPathAndNoFraming() {
        String image = "/images/00000000-0000-4000-8000-000000000001";

        assertThat(frame.image(image).src()).isEqualTo("/ctx" + image);
        assertThat(frame.image(image).rendition(ImageUse.TILE.aspect())).isNull();
    }

    @Test
    void anExternalImageKeepsItsAddress() {
        assertThat(frame.image("https://example.org/a.png").src()).isEqualTo("https://example.org/a.png");
        assertThat(frame.image("https://example.org/a.png").rendition(ImageUse.TILE.aspect())).isNull();
        assertThat(frame.image(null)).isNull();
    }
}
