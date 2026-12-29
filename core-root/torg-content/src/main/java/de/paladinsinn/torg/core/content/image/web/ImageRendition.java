/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.web;

import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import de.paladinsinn.torg.core.domain.image.ImageRegion;

import java.util.Locale;

/**
 * A use of a stored image with its framing (ADR-042), delivered as the original image and CSS: the box has the aspect
 * ratio of the use, and the image inside is placed so that the box shows the region of the framing
 * ({@link ImageFraming#region(double, double)}). The browser scales the image; the server never cuts it, because the
 * image function also stores WebP, which Java SE cannot read.
 *
 * <p>Without the size of the image (images stored before the framing) the image fills the box with
 * {@code object-fit: cover} around the focal point or the centre of the frame; a frame then does not zoom.</p>
 *
 * @param boxStyle   the inline style of the box, for example a {@code div}.
 * @param imageStyle the inline style of the {@code img} inside the box.
 */
public record ImageRendition(String boxStyle, String imageStyle) {
    private static final double PERCENT = 100.0;

    /**
     * @param image        the stored image; its framing {@code null} counts as {@link ImageFraming#CENTRE}.
     * @param targetAspect the aspect ratio of the use, width by height, for example {@code 16.0 / 9}.
     * @return the styles of the use.
     */
    public static ImageRendition of(final Image image, final double targetAspect) {
        return of(image.getFraming(), image.getWidth(), image.getHeight(), targetAspect);
    }

    /**
     * @param framing      the framing; {@code null} counts as {@link ImageFraming#CENTRE}.
     * @param width        the width of the image in pixels; {@code null} if unknown.
     * @param height       the height of the image in pixels; {@code null} if unknown.
     * @param targetAspect the aspect ratio of the use, width by height, {@code > 0}.
     * @return the styles of the use.
     */
    public static ImageRendition of(final ImageFraming framing, final Integer width, final Integer height,
                                    final double targetAspect) {
        if (!(targetAspect > 0)) {
            throw new IllegalArgumentException("The aspect ratio must be positive.");
        }
        ImageFraming chosen = framing == null ? ImageFraming.CENTRE : framing;
        String box = "position:relative;overflow:hidden;aspect-ratio:" + number(targetAspect) + ";";
        if (width == null || height == null || width <= 0 || height <= 0) {
            boolean frame = chosen.mode() == ImageFramingMode.FRAME && chosen.hasFrame();
            double x = frame ? chosen.cropX() + chosen.cropWidth() / 2 : chosen.focalX();
            double y = frame ? chosen.cropY() + chosen.cropHeight() / 2 : chosen.focalY();
            return new ImageRendition(box, "display:block;width:100%;height:100%;object-fit:cover;object-position:"
                    + number(x * PERCENT) + "% " + number(y * PERCENT) + "%;");
        }
        ImageRegion region = chosen.region((double) width / height, targetAspect);
        return new ImageRendition(box, "position:absolute;display:block;max-width:none;max-height:none;"
                + "width:" + number(PERCENT / region.width()) + "%;"
                + "height:" + number(PERCENT / region.height()) + "%;"
                + "left:" + number(-region.x() / region.width() * PERCENT) + "%;"
                + "top:" + number(-region.y() / region.height() * PERCENT) + "%;");
    }

    static String number(final double value) {
        String text = String.format(Locale.ROOT, "%.4f", value + 0.0)
                // The zeros at the end only, from the first one on: a linear search.
                .replaceAll("(?<!0)0++$", "").replaceAll("\\.$", "");
        return "-0".equals(text) ? "0" : text;
    }
}
