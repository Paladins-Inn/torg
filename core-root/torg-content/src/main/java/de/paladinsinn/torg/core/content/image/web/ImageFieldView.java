/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.web;

import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import lombok.Builder;

import java.util.List;
import java.util.Locale;

/**
 * The view of the shared image field {@code torg/images/imageField.jte} (ADR-042, ADR-054): a preview of the current
 * image, a file input, an optional URL input, an optional check box that removes the image, and an optional input of
 * the alternative text. The script {@code /torg/js/image-field.js} adds drag-and-drop and paste; without it the plain
 * inputs work alone. The form that contains the field needs {@code enctype="multipart/form-data"}.
 *
 * <p>The ids of the inputs start with {@link #id()}: {@code <id>-file}, {@code <id>-url}, {@code <id>-remove}, and
 * {@code <id>-alt}. A label that is {@code null} falls back to the text of the bundle {@code i18n/torg-images}; a hint
 * that is {@code null} is left out.</p>
 *
 * @param id             the prefix of the ids of the inputs, for example {@code f-image}.
 * @param fileName       the name of the file input; {@code null} for no file input, which needs a
 *                       {@code framingName}: the field then only frames the stored image {@code src}.
 * @param urlName        the name of the URL input; {@code null} for no URL input.
 * @param removeName     the name of the check box that removes the image; {@code null} for none.
 * @param altName        the name of the input of the alternative text; {@code null} for none.
 * @param url            the value of the URL input; {@code null} for none.
 * @param src            the preview of the current image as the browser loads it; {@code null} for none.
 * @param alt            the alternative text of the preview.
 * @param altValue       the value of the input of the alternative text.
 * @param uploadLabel    the label of the file input.
 * @param uploadHint     the hint of the file input, for example the accepted types and the size limit.
 * @param urlLabel       the label of the URL input.
 * @param urlHint        the hint of the URL input.
 * @param urlType        the type of the URL input: {@code url} (default), or {@code text} if the field also takes a
 *                       relative address such as {@code /images/<id>}.
 * @param urlPlaceholder the placeholder of the URL input; default {@code https://}.
 * @param urlDrop        whether an image dragged from another browser tab puts its address into the URL input; only
 *                       with a URL input.
 * @param removeLabel    the label of the check box that removes the image.
 * @param altLabel       the label of the input of the alternative text.
 * @param altHint        the hint of the input of the alternative text.
 * @param altMaxLength   the maximum length of the alternative text; default {@value #DEFAULT_ALT_MAX_LENGTH}.
 * @param accept         the media types of the file input; default {@value #DEFAULT_ACCEPT}.
 * @param maxSize        the size limit in bytes for the hint of the script; default that of the image policy;
 *                       {@code 0} for no check. The server checks the size again.
 * @param icon           the Bootstrap icon of the empty preview; default {@value #DEFAULT_ICON}.
 * @param previewClass   the classes of the preview box; default {@value #DEFAULT_PREVIEW_CLASS}.
 * @param error          the error of the image, for example an invalid upload; {@code null} for none.
 * @param urlError       the error of the URL input; {@code null} for none.
 * @param altError       the error of the alternative text; {@code null} for none.
 * @param framingName    the prefix of the names of the framing inputs, for example {@code imageFraming}; {@code null}
 *                       for no framing. The application reads them with {@link ImageFramingForm#read}.
 * @param aspectRatios   the presets of the aspect ratio of the frame, for example {@code 16:9}; empty for none.
 * @param framing        the stored framing, if the application knows it; {@code null} lets the script read it from
 *                       {@code <src>/framing} for a stored image.
 */
@Builder(toBuilder = true)
public record ImageFieldView(String id, String fileName, String urlName, String removeName, String altName,
                             String url, String src, String alt, String altValue,
                             String uploadLabel, String uploadHint, String urlLabel, String urlHint, String urlType,
                             String urlPlaceholder, boolean urlDrop, String removeLabel, String altLabel,
                             String altHint, Integer altMaxLength, String accept, Long maxSize, String icon,
                             String previewClass, String error, String urlError, String altError,
                             String framingName, List<String> aspectRatios, ImageFraming framing) {
    /** The media types of the image function (ADR-042). */
    public static final String DEFAULT_ACCEPT = "image/png,image/jpeg,image/webp";
    /** The icon of the empty preview. */
    public static final String DEFAULT_ICON = "bi-image";
    /** The classes of the preview box. */
    public static final String DEFAULT_PREVIEW_CLASS = "torg-image-preview";
    /** The maximum length of an alternative text. */
    public static final int DEFAULT_ALT_MAX_LENGTH = 250;
    private static final double PERCENT = 100.0;

    /**
     * Fills the defaults and drops the address drop without a URL input.
     */
    public ImageFieldView {
        fileName = fileName == null || fileName.isBlank() ? null : fileName;
        if (id == null || id.isBlank() || (fileName == null && framingName == null)) {
            throw new IllegalArgumentException(
                    "An image field needs an id and the name of its file input or of its framing.");
        }
        urlType = urlType == null ? "url" : urlType;
        urlPlaceholder = urlPlaceholder == null ? "https://" : urlPlaceholder;
        urlDrop = urlDrop && urlName != null;
        altMaxLength = altMaxLength == null ? DEFAULT_ALT_MAX_LENGTH : altMaxLength;
        accept = accept == null ? DEFAULT_ACCEPT : accept;
        maxSize = maxSize == null ? ImagePolicy.DEFAULT_MAX_SIZE : maxSize;
        icon = icon == null ? DEFAULT_ICON : icon;
        previewClass = previewClass == null ? DEFAULT_PREVIEW_CLASS : previewClass;
        aspectRatios = aspectRatios == null ? List.of() : List.copyOf(aspectRatios);
    }

    /** @return whether the field has a file input; without one it only frames the stored image. */
    public boolean hasFile() {
        return fileName != null;
    }

    /** @return whether the field offers the framing of the image. */
    public boolean hasFraming() {
        return framingName != null;
    }

    /** @return the stored framing, or the centre. */
    public ImageFraming framingOrCentre() {
        return framing == null ? ImageFraming.CENTRE : framing;
    }

    /** @return whether the framing starts in the mode of the frame. */
    public boolean frameMode() {
        return framingOrCentre().mode() == ImageFramingMode.FRAME;
    }

    /**
     * @param unit a relative value, {@code 0..1}; {@code null} for none.
     * @return the value in percent with one decimal for a number input; {@code null} for none.
     */
    public String percent(final Double unit) {
        return unit == null ? null : String.format(Locale.ROOT, "%.1f", unit * PERCENT);
    }

    /** @return whether the field has a URL input. */
    public boolean hasUrl() {
        return urlName != null;
    }

    /** @return whether the field has an input of the alternative text. */
    public boolean hasAlt() {
        return altName != null;
    }

    /** @return whether the field offers the removal: it has a check box and an image or an address to remove. */
    public boolean removable() {
        return removeName != null && (src != null || (url != null && !url.isBlank()));
    }

    /** @return the ids that describe the file input: its hint and its error. */
    public String fileDescribedBy() {
        return describedBy(id, uploadHint, error);
    }

    /** @return the ids that describe the URL input: its hint and its error; {@code null} for none. */
    public String urlDescribedBy() {
        return describedBy(id + "-url", urlHint, urlError);
    }

    /** @return the ids that describe the input of the alternative text: its hint and its error; {@code null} for none. */
    public String altDescribedBy() {
        return describedBy(id + "-alt", altHint, altError);
    }

    private static String describedBy(final String prefix, final String hint, final String error) {
        String ids = (hint == null ? "" : prefix + "-help") + (error == null ? "" : " " + prefix + "-error");
        return ids.isBlank() ? null : ids.strip();
    }
}
