/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.web;

import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

/**
 * Reads the framing that the shared image field sends (ADR-042). The inputs are named after a prefix, for example
 * {@code imageFraming}: {@code <prefix>Mode} ({@code FOCAL_POINT} or {@code FRAME}), {@code <prefix>FocalX},
 * {@code <prefix>FocalY}, {@code <prefix>CropX}, {@code <prefix>CropY}, {@code <prefix>CropWidth}, and
 * {@code <prefix>CropHeight}, all in percent of the image ({@code 0..100}).
 *
 * <p>The script of the field enables the inputs; without it they stay disabled, nothing is sent, and the stored framing
 * stays. Values outside {@code 0..100} are clamped. A frame without size, or one with a missing value, is dropped; the
 * mode {@code FRAME} without a frame falls back to the focal point.</p>
 */
public final class ImageFramingForm {
    private static final double PERCENT = 100.0;
    private static final double CENTRE = 0.5;

    private ImageFramingForm() {
    }

    /**
     * @param parameter the request parameters by name, for example {@code request::getParameter}.
     * @param prefix    the prefix of the input names.
     * @return the framing; empty if the form sent no mode or an unreadable value.
     */
    public static Optional<ImageFraming> read(final Function<String, String> parameter, final String prefix) {
        String mode = parameter.apply(prefix + "Mode");
        if (mode == null || mode.isBlank()) {
            return Optional.empty();
        }
        try {
            ImageFramingMode chosen = ImageFramingMode.valueOf(mode.strip().toUpperCase(Locale.ROOT));
            double focalX = unit(parameter.apply(prefix + "FocalX"), CENTRE);
            double focalY = unit(parameter.apply(prefix + "FocalY"), CENTRE);
            Double cropX = optionalUnit(parameter.apply(prefix + "CropX"));
            Double cropY = optionalUnit(parameter.apply(prefix + "CropY"));
            Double cropWidth = optionalUnit(parameter.apply(prefix + "CropWidth"));
            Double cropHeight = optionalUnit(parameter.apply(prefix + "CropHeight"));
            boolean frame = cropX != null && cropY != null && cropWidth != null && cropHeight != null
                    && cropWidth > 0 && cropHeight > 0;
            if (!frame) {
                return Optional.of(ImageFraming.of(ImageFramingMode.FOCAL_POINT, focalX, focalY, null, null, null,
                        null));
            }
            return Optional.of(ImageFraming.of(chosen, focalX, focalY, cropX, cropY,
                    Math.min(cropWidth, 1 - cropX), Math.min(cropHeight, 1 - cropY)));
        } catch (IllegalArgumentException unreadable) {
            // An unknown mode or a number that is no number: the stored framing stays.
            return Optional.empty();
        }
    }

    private static double unit(final String percent, final double fallback) {
        Double value = optionalUnit(percent);
        return value == null ? fallback : value;
    }

    private static Double optionalUnit(final String percent) {
        if (percent == null || percent.isBlank()) {
            return null;
        }
        double value = Double.parseDouble(percent.strip());
        if (Double.isNaN(value)) {
            throw new IllegalArgumentException("Not a number.");
        }
        return Math.max(0, Math.min(PERCENT, value)) / PERCENT;
    }
}
