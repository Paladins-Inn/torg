/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.web;

import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageFieldViewTest {
    private static ImageFieldView.ImageFieldViewBuilder minimal() {
        return ImageFieldView.builder().id("f-image").fileName("imageFile");
    }

    @Test
    void theDefaultsAreFilled() {
        var view = minimal().urlDrop(true).build();

        assertThat(view.urlType()).isEqualTo("url");
        assertThat(view.urlPlaceholder()).isEqualTo("https://");
        assertThat(view.urlDrop()).as("no URL input, no address drop").isFalse();
        assertThat(view.altMaxLength()).isEqualTo(ImageFieldView.DEFAULT_ALT_MAX_LENGTH);
        assertThat(view.accept()).isEqualTo(ImageFieldView.DEFAULT_ACCEPT);
        assertThat(view.maxSize()).isEqualTo(1_048_576L);
        assertThat(view.icon()).isEqualTo(ImageFieldView.DEFAULT_ICON);
        assertThat(view.previewClass()).isEqualTo(ImageFieldView.DEFAULT_PREVIEW_CLASS);
        assertThat(view.hasUrl()).isFalse();
        assertThat(view.hasAlt()).isFalse();
        assertThat(view.removable()).isFalse();
        assertThat(view.fileDescribedBy()).isNull();
        assertThat(view.urlDescribedBy()).isNull();
        assertThat(view.altDescribedBy()).isNull();
    }

    @Test
    void theAddressDropNeedsAUrlInput() {
        assertThat(minimal().urlName("imageUrl").urlDrop(true).build().urlDrop()).isTrue();
        assertThat(minimal().urlName("imageUrl").build().urlDrop()).isFalse();
    }

    @Test
    void aFieldNeedsAnIdAndAFileName() {
        assertThatThrownBy(() -> ImageFieldView.builder().fileName("file").build())
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ImageFieldView.builder().id(" ").fileName("file").build())
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ImageFieldView.builder().id("f").build())
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ImageFieldView.builder().id("f").fileName("").build())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theRemovalNeedsACheckBoxAndAnImageOrAnAddress() {
        assertThat(minimal().removeName("remove").build().removable()).isFalse();
        assertThat(minimal().removeName("remove").url(" ").build().removable()).isFalse();
        assertThat(minimal().removeName("remove").url("https://example.org/a.png").build().removable()).isTrue();
        assertThat(minimal().removeName("remove").src("/images/1").build().removable()).isTrue();
        assertThat(minimal().src("/images/1").build().removable()).isFalse();
    }

    @Test
    void theDescriptionsNameTheHintAndTheError() {
        var view = minimal().uploadHint("h").error("e").urlHint("h").altError("e").build();

        assertThat(view.fileDescribedBy()).isEqualTo("f-image-help f-image-error");
        assertThat(view.urlDescribedBy()).isEqualTo("f-image-url-help");
        assertThat(view.altDescribedBy()).isEqualTo("f-image-alt-error");
        assertThat(view.toBuilder().altName("alt").build().hasAlt()).isTrue();
    }

    @Test
    void theBundlesAreCompleteInAllFourLanguages() {
        assertThat(ResourceBundleCompleteness.problems(ImageFieldTexts.BUNDLE,
                List.of(Locale.GERMAN, Locale.forLanguageTag("es"), Locale.FRENCH), List.of())).isEmpty();
    }

    @Test
    void theTextsFollowTheLanguageAndFallBackToEnglish() {
        assertThat(ImageFieldTexts.forLocale(Locale.GERMAN).apply("images.field.alt")).isEqualTo("Alternativtext");
        assertThat(ImageFieldTexts.forLocale(Locale.forLanguageTag("es-ES")).apply("images.field.alt"))
                .isEqualTo("Texto alternativo");
        assertThat(ImageFieldTexts.forLocale(Locale.FRENCH).apply("images.field.alt")).isEqualTo("Texte alternatif");
        assertThat(ImageFieldTexts.forLocale(Locale.JAPANESE).apply("images.field.alt"))
                .isEqualTo("Alternative text");
        assertThat(ImageFieldTexts.forLocale(null).apply("images.field.alt")).isEqualTo("Alternative text");
        assertThat(ImageFieldTexts.forLocale(Locale.UK).apply("unknown.key")).isEqualTo("unknown.key");
    }
}
