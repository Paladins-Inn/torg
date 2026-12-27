/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.image;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/** The framing of an image (ADR-042): the checks of the values and the region that a use shows. */
class ImageFramingTest {
    private static final double TOLERANCE = 1e-9;

    @Test
    void theCentreIsTheDefault() {
        assertThat(ImageFraming.CENTRE.mode()).isEqualTo(ImageFramingMode.FOCAL_POINT);
        assertThat(ImageFraming.CENTRE.focalX()).isEqualTo(0.5);
        assertThat(ImageFraming.CENTRE.hasFrame()).isFalse();
        assertThat(ImageFraming.of(null, 0.2, 0.8, null, null, null, null).mode())
                .isEqualTo(ImageFramingMode.FOCAL_POINT);
    }

    @Test
    void theValuesMustLieInsideTheImage() {
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, -0.1, 0.5, null, null, null, null));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 1.1, null, null, null, null));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, Double.NaN, 0.5, null, null, null,
                null));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, 0.1, null, 0.5, 0.5));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, null, 0.1, 0.5, 0.5));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, 0.1, 0.1, null, 0.5));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, 0.1, 0.1, 0.5, null));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, 0.1, 0.1, 0.0, 0.5));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, 0.1, 0.1, 0.5, 0.0));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, 0.6, 0.1, 0.5, 0.5));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, 0.1, 0.6, 0.5, 0.5));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, 1.2, 0.1, 0.1, 0.1));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, 0.1, -0.1, 0.1, 0.1));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(ImageFramingMode.FRAME, 0.5, 0.5, null,
                null, null, null));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, null, null, 0.5, 0.5));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.of(null, 0.5, 0.5, null, null, null, 0.5));
    }

    @Test
    void aRoundedFrameIsCutAtTheEdge() {
        ImageFraming framing = ImageFraming.of(ImageFramingMode.FRAME, 0.5, 0.5, 0.5, 0.25, 0.5000000001, 0.75);

        assertThat(framing.cropWidth()).isEqualTo(0.5);
        assertThat(framing.cropHeight()).isEqualTo(0.75);
        assertThat(framing.hasFrame()).isTrue();
    }

    @Test
    void theFocalPointCutsTheLargestRegionAroundItAndStaysInsideTheImage() {
        // A 2:1 image in a square use: half of the width, centred on the focal point.
        ImageRegion region = ImageFraming.of(null, 0.3, 0.5, null, null, null, null).region(2, 1);
        assertThat(region.width()).isCloseTo(0.5, within(TOLERANCE));
        assertThat(region.height()).isCloseTo(1, within(TOLERANCE));
        assertThat(region.x()).isCloseTo(0.05, within(TOLERANCE));
        assertThat(region.y()).isCloseTo(0, within(TOLERANCE));

        // A focal point at the edge moves the region back into the image.
        assertThat(ImageFraming.of(null, 1, 0, null, null, null, null).region(2, 1).x()).isCloseTo(0.5,
                within(TOLERANCE));
        // A square image in a 16:9 use: the full width and part of the height.
        ImageRegion wide = ImageFraming.CENTRE.region(1, 16.0 / 9);
        assertThat(wide.width()).isCloseTo(1, within(TOLERANCE));
        assertThat(wide.height()).isCloseTo(9.0 / 16, within(TOLERANCE));
        assertThat(wide.y()).isCloseTo((1 - 9.0 / 16) / 2, within(TOLERANCE));
    }

    @Test
    void theFrameIsWidenedToTheAspectRatioOfTheUse() {
        // A square image with a frame of the left half: in a square use the frame becomes square around its centre.
        ImageFraming framing = ImageFraming.of(ImageFramingMode.FRAME, 0.5, 0.5, 0.0, 0.0, 0.5, 1.0);
        ImageRegion square = framing.region(1, 1);
        assertThat(square.width()).isCloseTo(1, within(TOLERANCE));
        assertThat(square.x()).isCloseTo(0, within(TOLERANCE));

        // The same frame in a tall 1:4 use grows in height, which the image cannot give: the region shrinks.
        ImageRegion tall = framing.region(1, 0.25);
        assertThat(tall.height()).isCloseTo(1, within(TOLERANCE));
        assertThat(tall.width()).isCloseTo(0.25, within(TOLERANCE));
        assertThat(tall.x()).isCloseTo(0.125, within(TOLERANCE));

        // A frame of the aspect ratio of the use is shown as it is.
        ImageRegion exact = ImageFraming.of(ImageFramingMode.FRAME, 0.5, 0.5, 0.1, 0.2, 0.4, 0.3).region(1.5, 2);
        assertThat(exact.x()).isCloseTo(0.1, within(TOLERANCE));
        assertThat(exact.y()).isCloseTo(0.2, within(TOLERANCE));
        assertThat(exact.width()).isCloseTo(0.4, within(TOLERANCE));
        assertThat(exact.height()).isCloseTo(0.3, within(TOLERANCE));

        // In the mode of the focal point a stored frame is ignored.
        assertThat(ImageFraming.of(ImageFramingMode.FOCAL_POINT, 0.5, 0.5, 0.0, 0.0, 0.5, 1.0).region(1, 1).width())
                .isCloseTo(1, within(TOLERANCE));
    }

    @Test
    void aStoredFrameModeWithoutFrameCutsAroundTheFocalPoint() {
        // A stored row is read without the checks of of(); a frame mode without frame falls back to the focal point.
        ImageRegion region = new ImageFraming(ImageFramingMode.FRAME, 0.5, 0.5, null, null, null, null).region(2, 1);

        assertThat(region.width()).isCloseTo(0.5, within(TOLERANCE));
        assertThat(region.x()).isCloseTo(0.25, within(TOLERANCE));
    }

    @Test
    void theAspectRatiosMustBePositive() {
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.CENTRE.region(0, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> ImageFraming.CENTRE.region(1, -1));
    }
}
