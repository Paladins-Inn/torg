/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.web;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the shared image field from its template source (ADR-042, ADR-054). The applications compile the same
 * source; this test compiles it at runtime.
 */
class ImageFieldFragmentTest {
    private static final Function<String, String> TEXT = ImageFieldTexts.forLocale(Locale.UK);
    private static final String TEMPLATE = "torg/images/imageField.jte";
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-image-field-test-classes"), ContentType.Html,
                ImageFieldFragmentTest.class.getClassLoader());
    }

    private static String render(final ImageFieldView view, final Function<String, String> text) {
        var output = new StringOutput();
        engine.render(TEMPLATE, Map.of("view", view, "text", text), output);
        return output.toString();
    }

    @Test
    void aPlainFieldHasTheFileInputWithItsLabelAndTheHiddenDropText() {
        var html = render(ImageFieldView.builder().id("f-image").fileName("imageFile").build(), TEXT);

        assertThat(html).contains("id=\"f-image-field\"", "data-torg-image-field",
                "data-accept=\"image/png,image/jpeg,image/webp\"", "data-max-size=\"1048576\"",
                "<label class=\"form-label\" for=\"f-image-file\">", "Upload an image",
                "id=\"f-image-file\" name=\"imageFile\" type=\"file\"",
                "id=\"f-image-drop\" hidden", "Drag an image here, paste it, or choose a file.",
                "id=\"f-image-client-error\" hidden", "data-text-chosen=\"Image chosen: {0}\"",
                "data-text-size=\"The file {0} is larger than {1}. The server will reject it.\"",
                "class=\"torg-image-preview mb-3\" id=\"f-image-preview\"", "bi-image")
                .doesNotContain("aria-describedby", "aria-invalid", "is-invalid", "data-url-drop", "<img",
                        "id=\"f-image-url\"", "id=\"f-image-remove\"", "id=\"f-image-alt\"");
    }

    @Test
    void aFullFieldHasAllInputsWithTheirHintsAndErrors() {
        var view = ImageFieldView.builder().id("f-logo").fileName("logoFile").urlName("logoUrl")
                .removeName("logoRemove").altName("logoAlt").url("https://example.org/logo.png")
                .src("/ctx/images/1").alt("Logo <b>").altValue("SYN logo").uploadLabel("Logo file")
                .uploadHint("PNG only").urlLabel("Logo address").urlHint("Downloaded once").removeLabel("Drop logo")
                .altLabel("Logo text").altHint("Describe it").altMaxLength(100).accept("image/png").maxSize(2048L)
                .urlDrop(true).icon("bi-flag").previewClass("app-preview").error("Invalid image")
                .urlError("Not public").altError("Too long").build();

        var html = render(view, TEXT);

        assertThat(html).contains("data-url-drop=\"true\"", "data-max-size=\"2048\"", "data-accept=\"image/png\"",
                "Drag an image file or an image from another tab here, paste it, or choose a file.",
                "class=\"app-preview mb-3\"", "src=\"/ctx/images/1\"", "alt=\"Logo &lt;b>\"",
                "referrerpolicy=\"no-referrer\"", "Logo file",
                "class=\"form-control is-invalid\" id=\"f-logo-file\"",
                "accept=\"image/png\" aria-describedby=\"f-logo-help f-logo-error\"",
                "id=\"f-logo-help\">PNG only", "id=\"f-logo-error\">Invalid image",
                "<label class=\"form-label\" for=\"f-logo-url\">Logo address</label>",
                "name=\"logoUrl\"", "type=\"url\" value=\"https://example.org/logo.png\" placeholder=\"https://\"",
                "inputmode=\"url\"", "aria-describedby=\"f-logo-url-help f-logo-url-error\"",
                "id=\"f-logo-url-help\">Downloaded once", "id=\"f-logo-url-error\">Not public",
                "id=\"f-logo-remove\" name=\"logoRemove\"", "Drop logo",
                "<label class=\"form-label\" for=\"f-logo-alt\">Logo text</label>", "name=\"logoAlt\"",
                "maxlength=\"100\" value=\"SYN logo\"", "aria-describedby=\"f-logo-alt-help f-logo-alt-error\"",
                "id=\"f-logo-alt-help\">Describe it", "id=\"f-logo-alt-error\">Too long")
                .doesNotContain("bi-flag");
        assertThat(html.split("aria-invalid=\"true\"", -1)).hasSize(4);
    }

    @Test
    void theLabelsFallBackToTheBundleAndAnEmptyFieldOffersNoRemoval() {
        var view = ImageFieldView.builder().id("f-image").fileName("imageFile").urlName("image")
                .removeName("removeImage").altName("alt").urlType("text").urlPlaceholder("/images/…").url(" ")
                .build();

        var html = render(view, TEXT);

        assertThat(html).contains("Image address", "Alternative text", "type=\"text\"",
                "placeholder=\"/images/…\"", "maxlength=\"250\"")
                .doesNotContain("id=\"f-image-remove\"", "aria-describedby", "data-url-drop");
    }

    @Test
    void anImageWithoutAltTextGetsTheDefaultAltAndTheRemovalOfTheDefaultLabel() {
        var view = ImageFieldView.builder().id("f-image").fileName("imageFile").removeName("removeImage")
                .src("/images/2").build();

        var html = render(view, TEXT);

        assertThat(html).contains("alt=\"Current image\"", "id=\"f-image-remove\"", "Remove the image");
    }

    @Test
    void theTextsFollowTheLanguage() {
        var html = render(ImageFieldView.builder().id("f").fileName("file").build(),
                ImageFieldTexts.forLocale(Locale.GERMAN));

        assertThat(html).contains("Bild hochladen", "Ziehen Sie ein Bild hierher");
    }

    @Test
    void theScriptIsServedBesideTheFragment() {
        assertThat(Files.exists(Path.of("src", "main", "resources", "META-INF", "resources", "torg", "js",
                "image-field.js"))).isTrue();
    }
}
