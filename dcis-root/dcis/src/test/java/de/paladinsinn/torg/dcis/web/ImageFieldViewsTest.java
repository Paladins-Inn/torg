/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.image.web.ImageFieldView;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.FactionImageField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The views of the shared image field in the forms of the DCIS (ADR-042, ADR-054): the input names that the controllers
 * read, the texts of the DCIS bundle, and the error of an invalid upload. All names are synthetic.
 */
class ImageFieldViewsTest {
    private final MessageLocalizer t = TestLocalizer.create();

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void thePortraitKeepsItsInputNamesAndShowsAnInvalidUpload() {
        ImageFieldView view = ImageFieldViews.portrait(t, "/images/1", "/ctx/images/1", "SYN Agent",
                List.of(t.text("error.image-invalid")));

        assertThat(view.id()).isEqualTo("f-portrait");
        assertThat(view.fileName()).isEqualTo("portraitFile");
        assertThat(view.urlName()).isEqualTo("portraitUrl");
        assertThat(view.removeName()).isEqualTo("portraitRemove");
        assertThat(view.hasAlt()).isFalse();
        assertThat(view.alt()).isEqualTo(t.text("portrait.alt", "SYN Agent"));
        assertThat(view.urlType()).isEqualTo("text");
        assertThat(view.urlDrop()).isTrue();
        assertThat(view.icon()).isEqualTo("bi-person-badge");
        assertThat(view.framingName()).isEqualTo("portraitFraming");
        assertThat(view.aspectRatios()).containsExactly("3:4", "1:1");
        assertThat(view.error()).isEqualTo(t.text("error.image-invalid"));
        assertThat(ImageFieldViews.portrait(t, null, null, "SYN", List.of("Other")).error()).isNull();
    }

    @Test
    void theTitleImageKeepsItsInputNames() {
        ImageFieldView view = ImageFieldViews.titleImage(t, null, null, "SYN Mission", List.of());

        assertThat(view.id()).isEqualTo("f-image");
        assertThat(view.fileName()).isEqualTo("imageFile");
        assertThat(view.urlName()).isEqualTo("imageUrl");
        assertThat(view.removeName()).isEqualTo("imageRemove");
        assertThat(view.uploadLabel()).isEqualTo(t.text("image.upload"));
        assertThat(view.previewClass()).isEqualTo(ImageFieldViews.TITLE_PREVIEW);
        assertThat(view.framingName()).isEqualTo("imageFraming");
        assertThat(view.aspectRatios()).containsExactly("16:9", "4:3", "1:1");
        assertThat(view.error()).isNull();
        assertThat(ImageFieldViews.titleImage(t, null, null, "SYN", null).error()).isNull();
    }

    @Test
    void theDecisionPointTakesAStoredImageButNoDraggedAddress() {
        ImageFieldView view = ImageFieldViews.decisionPoint(t, "/images/2", "/ctx/images/2", "SYN Point", List.of());

        assertThat(view.urlName()).isEqualTo("image");
        assertThat(view.removeName()).isEqualTo("removeImage");
        assertThat(view.url()).isEqualTo("/images/2");
        assertThat(view.urlPlaceholder()).isEqualTo("/images/…");
        assertThat(view.urlHint()).isEqualTo(t.text("decision-point.image.stored.hint"));
        assertThat(view.urlDrop()).isFalse();
        assertThat(view.removable()).isTrue();
        assertThat(view.framingName()).isEqualTo("imageFraming");
        assertThat(view.aspectRatios()).containsExactly("16:9", "4:3", "1:1");
    }

    @Test
    void aFactionImageHasItsAlternativeTextAndItsErrors() {
        FactionImageField logo = new FactionImageField("logo", "Logo", "PNG, JPEG, or WebP", "https://example.org/a.png",
                "/ctx/images/3", "SYN logo", "image/png", "Image error", "Alt error");

        ImageFieldView view = ImageFieldViews.faction(t, logo, true);

        assertThat(view.id()).isEqualTo("f-logo");
        assertThat(view.fileName()).isEqualTo("logoFile");
        assertThat(view.urlName()).isEqualTo("logoUrl");
        assertThat(view.removeName()).isEqualTo("logoRemove");
        assertThat(view.altName()).isEqualTo("logoAlt");
        assertThat(view.alt()).isEqualTo("SYN logo");
        assertThat(view.altValue()).isEqualTo("SYN logo");
        assertThat(view.uploadHint()).isEqualTo("PNG, JPEG, or WebP");
        assertThat(view.accept()).isEqualTo("image/png");
        assertThat(view.urlType()).isEqualTo("url");
        assertThat(view.urlDrop()).isTrue();
        assertThat(view.error()).isEqualTo("Image error");
        assertThat(view.altError()).isEqualTo("Alt error");
        assertThat(view.fileDescribedBy()).isEqualTo("f-logo-help f-logo-error");

        ImageFieldView empty = ImageFieldViews.faction(t, new FactionImageField("favicon", "Favicon", "PNG", null,
                null, null, "image/png", null, null), false);
        assertThat(empty.hasUrl()).as("no URL input without the shared import").isFalse();
        assertThat(empty.alt()).isEqualTo(t.text("factions.images.preview", "Favicon"));
        assertThat(empty.altValue()).isNull();
        assertThat(empty.removable()).isFalse();
    }

    @Test
    void theTextsFollowTheLanguageOfTheUser() {
        assertThat(ImageFieldViews.texts(t).apply("images.field.upload")).isEqualTo("Upload an image");
        assertThat(ImageFieldViews.texts(t.forLocale(Locale.GERMAN)).apply("images.field.upload"))
                .isEqualTo("Bild hochladen");
    }
}
