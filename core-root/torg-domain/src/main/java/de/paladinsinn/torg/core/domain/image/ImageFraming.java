/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.image;

/**
 * The framing of a stored image (ADR-042): non-destructive data that tells how a use of the image cuts it. The image
 * itself stays unchanged. All coordinates are relative to the size of the image: {@code 0} is the left or top edge,
 * {@code 1} the right or bottom edge.
 *
 * <p>In the mode {@link ImageFramingMode#FOCAL_POINT} a use cuts the image around the focal point. In the mode
 * {@link ImageFramingMode#FRAME} it shows the frame, widened to its aspect ratio. Both values are kept when the mode
 * changes, so the frame may be set in the mode of the focal point and the other way round.</p>
 *
 * @param mode       the mode.
 * @param focalX     the horizontal position of the focal point, {@code 0..1}.
 * @param focalY     the vertical position of the focal point, {@code 0..1}.
 * @param cropX      the left edge of the frame, {@code 0..1}; {@code null} for no frame.
 * @param cropY      the top edge of the frame, {@code 0..1}; {@code null} for no frame.
 * @param cropWidth  the width of the frame, {@code > 0}; the frame ends inside the image; {@code null} for no frame.
 * @param cropHeight the height of the frame, {@code > 0}; the frame ends inside the image; {@code null} for no frame.
 */
public record ImageFraming(ImageFramingMode mode, double focalX, double focalY, Double cropX, Double cropY,
                           Double cropWidth, Double cropHeight) {
    /** The framing of an image without framing data: the focal point in the centre. */
    public static final ImageFraming CENTRE = new ImageFraming(ImageFramingMode.FOCAL_POINT, 0.5, 0.5, null, null,
            null, null);

    /** The tolerance of the edges, for values rounded by a form. */
    private static final double EPSILON = 1e-6;

    /**
     * Checks and creates a framing.
     *
     * @param mode       the mode; {@code null} selects {@link ImageFramingMode#FOCAL_POINT}.
     * @param focalX     the horizontal position of the focal point, {@code 0..1}.
     * @param focalY     the vertical position of the focal point, {@code 0..1}.
     * @param cropX      the left edge of the frame; {@code null} for no frame (then all four are {@code null}).
     * @param cropY      the top edge of the frame.
     * @param cropWidth  the width of the frame.
     * @param cropHeight the height of the frame.
     * @return the framing.
     * @throws IllegalArgumentException if a value lies outside the image, the frame is incomplete or empty, or the mode
     *                                  {@link ImageFramingMode#FRAME} has no frame.
     */
    public static ImageFraming of(final ImageFramingMode mode, final double focalX, final double focalY,
                                  final Double cropX, final Double cropY, final Double cropWidth,
                                  final Double cropHeight) {
        ImageFramingMode chosen = mode == null ? ImageFramingMode.FOCAL_POINT : mode;
        requireUnit("focalX", focalX);
        requireUnit("focalY", focalY);
        boolean none = cropX == null && cropY == null && cropWidth == null && cropHeight == null;
        if (!none) {
            if (cropX == null || cropY == null || cropWidth == null || cropHeight == null) {
                throw new IllegalArgumentException("A frame needs its position and its size.");
            }
            requireUnit("cropX", cropX);
            requireUnit("cropY", cropY);
            if (!(cropWidth > 0) || !(cropHeight > 0) || cropX + cropWidth > 1 + EPSILON
                    || cropY + cropHeight > 1 + EPSILON) {
                throw new IllegalArgumentException("The frame must have a size and lie inside the image.");
            }
        } else if (chosen == ImageFramingMode.FRAME) {
            throw new IllegalArgumentException("The mode FRAME needs a frame.");
        }
        return new ImageFraming(chosen, focalX, focalY, cropX, cropY,
                none ? null : Math.min(cropWidth, 1 - cropX), none ? null : Math.min(cropHeight, 1 - cropY));
    }

    private static void requireUnit(final String name, final double value) {
        if (!(value >= 0 && value <= 1)) {
            throw new IllegalArgumentException(name + " must lie between 0 and 1.");
        }
    }

    /** @return whether the framing has a frame. */
    public boolean hasFrame() {
        return cropX != null;
    }

    /**
     * The region of the image that a use with the given aspect ratio shows: the frame widened to the aspect ratio in
     * the mode {@link ImageFramingMode#FRAME}, else the largest region of the aspect ratio around the focal point. A
     * region that would leave the image is moved back into it, and one larger than the image is made smaller.
     *
     * @param imageAspect  the aspect ratio of the image, width by height in pixels, {@code > 0}.
     * @param targetAspect the aspect ratio of the use, width by height, {@code > 0}.
     * @return the region, relative to the image.
     */
    public ImageRegion region(final double imageAspect, final double targetAspect) {
        if (!(imageAspect > 0) || !(targetAspect > 0)) {
            throw new IllegalArgumentException("The aspect ratios must be positive.");
        }
        double width;
        double height;
        double centreX;
        double centreY;
        if (mode == ImageFramingMode.FRAME && hasFrame()) {
            width = cropWidth;
            height = cropHeight;
            // Relative width and height of the frame in pixels: width * imageAspect against height.
            if (width * imageAspect / height < targetAspect) {
                width = height * targetAspect / imageAspect;
            } else {
                height = width * imageAspect / targetAspect;
            }
            centreX = cropX + cropWidth / 2;
            centreY = cropY + cropHeight / 2;
        } else {
            width = Math.min(1, targetAspect / imageAspect);
            height = Math.min(1, imageAspect / targetAspect);
            centreX = focalX;
            centreY = focalY;
        }
        double scale = Math.max(1, Math.max(width, height));
        width /= scale;
        height /= scale;
        return new ImageRegion(clamp(centreX - width / 2, 1 - width), clamp(centreY - height / 2, 1 - height),
                width, height);
    }

    private static double clamp(final double value, final double max) {
        return Math.max(0, Math.min(max, value));
    }
}
