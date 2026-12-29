/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.web;

import de.paladinsinn.torg.core.content.image.persistence.ImageEntity;
import de.paladinsinn.torg.core.content.image.persistence.ImageEntityMapperImpl;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * The framing of the shared image field (ADR-042): the values that the form sends, the CSS of a use, the view, and the
 * flat columns of the entity.
 */
class ImageFramingWebTest {
    private static Map<String, String> form(final String... pairs) {
        Map<String, String> values = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            values.put("imageFraming" + pairs[i], pairs[i + 1]);
        }
        return values;
    }

    @Test
    void withoutAModeTheStoredFramingStays() {
        assertThat(ImageFramingForm.read(form()::get, "imageFraming")).isEmpty();
        assertThat(ImageFramingForm.read(form("Mode", " ")::get, "imageFraming")).isEmpty();
        assertThat(ImageFramingForm.read(form("Mode", "ZOOM")::get, "imageFraming")).isEmpty();
        assertThat(ImageFramingForm.read(form("Mode", "FRAME", "FocalX", "x")::get, "imageFraming")).isEmpty();
        assertThat(ImageFramingForm.read(form("Mode", "FRAME", "FocalX", "NaN")::get, "imageFraming")).isEmpty();
        // A frame at the right edge has no width left.
        assertThat(ImageFramingForm.read(form("Mode", "FRAME", "CropX", "100", "CropY", "0", "CropWidth", "10",
                "CropHeight", "10")::get, "imageFraming")).isEmpty();
    }

    @Test
    void theFocalPointIsReadInPercentAndClamped() {
        var framing = ImageFramingForm.read(form("Mode", "focal_point", "FocalX", "25", "FocalY", "150")::get,
                "imageFraming").orElseThrow();

        assertThat(framing.mode()).isEqualTo(ImageFramingMode.FOCAL_POINT);
        assertThat(framing.focalX()).isEqualTo(0.25);
        assertThat(framing.focalY()).isEqualTo(1.0);
        assertThat(framing.hasFrame()).isFalse();
        assertThat(ImageFramingForm.read(form("Mode", "FOCAL_POINT", "FocalX", "")::get, "imageFraming")
                .orElseThrow().focalX()).isEqualTo(0.5);
    }

    @Test
    void aFrameIsReadAndCutAtTheEdgeAndAnIncompleteFrameFallsBackToTheFocalPoint() {
        var frame = ImageFramingForm.read(form("Mode", "FRAME", "FocalX", "50", "FocalY", "50", "CropX", "60",
                "CropY", "-5", "CropWidth", "70", "CropHeight", "50")::get, "imageFraming").orElseThrow();
        assertThat(frame.mode()).isEqualTo(ImageFramingMode.FRAME);
        assertThat(frame.cropX()).isEqualTo(0.6);
        assertThat(frame.cropY()).isEqualTo(0.0);
        assertThat(frame.cropWidth()).isCloseTo(0.4, org.assertj.core.api.Assertions.within(1e-9));
        assertThat(frame.cropHeight()).isEqualTo(0.5);

        for (Map<String, String> incomplete : new Map[]{form("Mode", "FRAME", "CropX", "10"),
            form("Mode", "FRAME", "CropX", "10", "CropY", "10", "CropWidth", "0", "CropHeight", "10"),
            form("Mode", "FRAME", "CropX", "10", "CropY", "10", "CropWidth", "10", "CropHeight", "0"),
            form("Mode", "FRAME", "CropX", "10", "CropY", "10", "CropWidth", "10"),
            form("Mode", "FRAME", "CropY", "10", "CropWidth", "10", "CropHeight", "10"),
            form("Mode", "FRAME", "CropX", "10", "CropWidth", "10", "CropHeight", "10"),
            form("Mode", "FRAME", "CropX", "10", "CropY", "10", "CropHeight", "10")}) {
            var framing = ImageFramingForm.read(incomplete::get, "imageFraming").orElseThrow();
            assertThat(framing.mode()).isEqualTo(ImageFramingMode.FOCAL_POINT);
            assertThat(framing.hasFrame()).isFalse();
        }
        // In the mode of the focal point a frame is kept for later.
        assertThat(ImageFramingForm.read(form("Mode", "FOCAL_POINT", "CropX", "0", "CropY", "0", "CropWidth", "50",
                "CropHeight", "50")::get, "imageFraming").orElseThrow().hasFrame()).isTrue();
    }

    @Test
    void theRenditionShowsTheRegionOfTheFramingWithTheSize() {
        var rendition = ImageRendition.of(ImageFraming.of(null, 0.3, 0.5, null, null, null, null), 200, 100, 1);

        assertThat(rendition.boxStyle()).isEqualTo("position:relative;overflow:hidden;aspect-ratio:1;");
        assertThat(rendition.imageStyle()).isEqualTo("position:absolute;display:block;max-width:none;max-height:none;"
                + "width:200%;height:100%;left:-10%;top:0%;");
        assertThat(ImageRendition.of(Image.builder().width(200).height(100).build(), 1)).isEqualTo(
                ImageRendition.of(ImageFraming.CENTRE, 200, 100, 1));
        assertThat(ImageRendition.of(null, 100, 100, 16.0 / 9).boxStyle()).contains("aspect-ratio:1.7778;");
    }

    @Test
    void withoutTheSizeTheRenditionCoversTheBoxAroundTheFocalPointOrTheFrame() {
        assertThat(ImageRendition.of(ImageFraming.of(null, 0.25, 0.75, null, null, null, null), null, null, 1)
                .imageStyle()).isEqualTo("display:block;width:100%;height:100%;object-fit:cover;object-position:25% 75%;");
        assertThat(ImageRendition.of(ImageFraming.of(ImageFramingMode.FRAME, 0.5, 0.5, 0.0, 0.2, 0.4, 0.2), 0, 10, 1)
                .imageStyle()).endsWith("object-position:20% 30%;");
        assertThat(ImageRendition.of(ImageFraming.CENTRE, 10, null, 1).imageStyle()).contains("50% 50%");
        assertThat(ImageRendition.of(ImageFraming.CENTRE, 10, 0, 1).imageStyle()).contains("object-fit:cover");
        assertThatIllegalArgumentException().isThrownBy(() -> ImageRendition.of(ImageFraming.CENTRE, 1, 1, 0));
        // A stored frame mode without a frame covers around the focal point.
        assertThat(ImageRendition.of(new ImageFraming(ImageFramingMode.FRAME, 0.1, 0.9, null, null, null, null), null,
                null, 1).imageStyle()).endsWith("object-position:10% 90%;");
        assertThat(ImageRendition.number(-0.00001)).isEqualTo("0");
        assertThat(ImageRendition.number(12.5)).isEqualTo("12.5");
        assertThat(ImageRendition.number(100)).isEqualTo("100");
        assertThat(ImageRendition.number(10.0203)).isEqualTo("10.0203");
        assertThat(ImageRendition.number(0.1)).isEqualTo("0.1");
    }

    @Test
    void theViewOffersTheFramingWithItsValues() {
        var plain = ImageFieldView.builder().id("f").fileName("file").build();
        assertThat(plain.hasFraming()).isFalse();
        assertThat(plain.aspectRatios()).isEmpty();
        assertThat(plain.framingOrCentre()).isEqualTo(ImageFraming.CENTRE);
        assertThat(plain.frameMode()).isFalse();
        assertThat(plain.percent(null)).isNull();
        assertThat(plain.percent(0.255)).isEqualTo("25.5");

        var framed = plain.toBuilder().framingName("imageFraming").aspectRatios(java.util.List.of("16:9"))
                .framing(ImageFraming.of(ImageFramingMode.FRAME, 0.5, 0.5, 0.0, 0.0, 1.0, 1.0)).build();
        assertThat(framed.hasFraming()).isTrue();
        assertThat(framed.frameMode()).isTrue();
        assertThat(framed.aspectRatios()).containsExactly("16:9");
    }

    @Test
    void theEntityStoresTheFramingInFlatColumns() {
        var mapper = new ImageEntityMapperImpl();
        var framing = ImageFraming.of(ImageFramingMode.FRAME, 0.2, 0.3, 0.1, 0.1, 0.5, 0.5);
        var image = Image.builder().id(UUID.randomUUID()).owner("jane").contentType("image/png").data(new byte[]{1})
                .width(4).height(3).framing(framing).build();

        ImageEntity entity = mapper.toEntity(image);
        assertThat(entity.getFramingMode()).isEqualTo("FRAME");
        assertThat(entity.getCropWidth()).isEqualTo(0.5);
        assertThat(entity.getWidth()).isEqualTo(4);
        assertThat(mapper.toDomain(entity).getFraming()).isEqualTo(framing);

        entity.setFocalX(null);
        entity.setFocalY(null);
        assertThat(mapper.toDomain(entity).getFraming().focalX()).isEqualTo(0.5);
        assertThat(mapper.toDomain(entity).getFraming().focalY()).isEqualTo(0.5);
        ImageEntity none = mapper.toEntity(image.toBuilder().framing(null).build());
        assertThat(none.getFramingMode()).isNull();
        assertThat(mapper.toDomain(none).getFraming()).isNull();
    }
}
