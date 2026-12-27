/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.web;

import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the framing of the shared image field and the framed image from their template sources (ADR-042, ADR-054).
 */
class ImageFramingFragmentTest {
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-image-framing-test-classes"), ContentType.Html,
                ImageFramingFragmentTest.class.getClassLoader());
    }

    private static String render(final String template, final Map<String, Object> parameters) {
        var output = new StringOutput();
        engine.render(template, parameters, output);
        return output.toString();
    }

    private static String field(final ImageFieldView view) {
        return render("torg/images/imageField.jte", Map.of("view", view,
                "text", ImageFieldTexts.forLocale(Locale.UK)));
    }

    @Test
    void theFramingIsHiddenAndDisabledUntilTheScriptEnablesIt() {
        var html = field(ImageFieldView.builder().id("f-image").fileName("imageFile").framingName("imageFraming")
                .aspectRatios(List.of("16:9", "1:1")).build());

        assertThat(html).contains("id=\"f-image-framing\" data-torg-image-framing hidden",
                "aria-describedby=\"f-image-framing-help\"", "<legend class=\"form-label fs-6\">Framing</legend>",
                "<legend class=\"form-label small mb-1\">How pages cut the image</legend>",
                "id=\"f-image-mode-focal\" name=\"imageFramingMode\" value=\"FOCAL_POINT\"",
                "<label class=\"form-check-label\" for=\"f-image-mode-frame\">Frame</label>",
                "<label class=\"form-label small\" for=\"f-image-focal-x\">Focal point from the left (%)</label>",
                "name=\"imageFramingFocalX\"", "value=\"50.0\"", "name=\"imageFramingCropHeight\"",
                "data-aspect=\"16/9\"", ">16:9</button>", "data-aspect=\"1/1\"", "Reset the frame",
                "data-text-marker=\"Focal point at {0} % from the left and {1} % from the top.",
                "role=\"group\" aria-label=\"Aspect ratio of the frame\"")
                .doesNotContain("data-framing-known");
        // Every framing input and button is disabled without the script; nothing is sent then.
        var framing = html.substring(html.indexOf("data-torg-image-framing"));
        assertThat(framing.split("disabled", -1).length - 1).isEqualTo(12);
        assertThat(html).containsPattern("value=\"FOCAL_POINT\"\\s+checked");
    }

    @Test
    void aStoredFrameStartsInTheModeOfTheFrame() {
        var html = field(ImageFieldView.builder().id("f-image").fileName("imageFile").framingName("imageFraming")
                .framing(ImageFraming.of(ImageFramingMode.FRAME, 0.25, 0.5, 0.1, 0.2, 0.3, 0.4)).build());

        assertThat(html).contains("data-framing-known=\"true\"", "value=\"25.0\"", "value=\"10.0\"", "value=\"40.0\"")
                .containsPattern("value=\"FRAME\"\\s+checked");
    }

    @Test
    void aFieldWithoutFramingHasNone() {
        assertThat(field(ImageFieldView.builder().id("f").fileName("file").build())).doesNotContain("framing");
    }

    @Test
    void theFramedImageCarriesTheStylesOfTheRendition() {
        var parameters = new HashMap<String, Object>();
        parameters.put("rendition", ImageRendition.of(ImageFraming.CENTRE, 100, 100, 2));
        parameters.put("src", "/images/1");
        parameters.put("alt", "SYN image");
        var plain = render("torg/images/framedImage.jte", parameters);
        parameters.put("boxClass", "app-title");
        var styled = render("torg/images/framedImage.jte", parameters);

        assertThat(plain).contains("class=\"torg-framed-image\"", "aspect-ratio:2;", "src=\"/images/1\"",
                "alt=\"SYN image\"", "loading=\"lazy\"", "width:100%;height:200%;left:0%;top:-50%;");
        assertThat(styled).contains("class=\"torg-framed-image app-title\"");
    }

    @Test
    void theFramingScriptIsServedBesideTheFragment() {
        assertThat(Files.exists(Path.of("src", "main", "resources", "META-INF", "resources", "torg", "js",
                "image-framing.js"))).isTrue();
    }
}
