/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.web;

import de.paladinsinn.torg.core.domain.image.ImageFraming;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The shared image field without a file input: it only frames a stored image (ADR-042). */
class ImageFramingOnlyFieldTest {
    @Test
    void aFieldWithoutAFileInputOnlyFramesTheStoredImage() {
        ImageFieldView view = ImageFieldView.builder().id("f-one").fileName(" ").framingName("one")
                .src("/images/1").alt("SYN image").framing(ImageFraming.CENTRE).build();
        TemplateEngine engine = TemplateEngine.create(
                new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-image-framing-only-test-classes"), ContentType.Html,
                ImageFramingOnlyFieldTest.class.getClassLoader());
        var html = new StringOutput();
        engine.render("torg/images/imageField.jte",
                Map.of("view", view, "text", ImageFieldTexts.forLocale(Locale.UK)), html);

        assertThat(view.hasFile()).isFalse();
        assertThat(ImageFieldView.builder().id("f").fileName("file").build().hasFile()).isTrue();
        assertThat(html.toString()).contains("id=\"f-one-preview\"", "src=\"/images/1\"", "name=\"oneMode\"",
                "data-framing-known=\"true\"").doesNotContain("type=\"file\"", "torg-image-drop\"");
    }
}
