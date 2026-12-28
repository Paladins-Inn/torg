/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.web;

import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The images of a page read their framings together (ADR-042). */
class FramedImagesTest {
    private static final UUID FIRST = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID MISSING = UUID.fromString("00000000-0000-4000-8000-000000000003");
    private static final ImageFraming LEFT = ImageFraming.of(ImageFramingMode.FOCAL_POINT, 0, 0.5, null, null, null,
            null);

    private final List<Collection<UUID>> lookups = new ArrayList<>();
    private final FramedImages images = new FramedImages(new ImageQuery() {
        @Override
        public Optional<Image> findById(final UUID id) {
            throw new AssertionError("The page needs no data of an image.");
        }

        @Override
        public List<Image> findAllDetails(final Collection<UUID> ids) {
            lookups.add(ids);
            return ids.stream().filter(id -> !MISSING.equals(id))
                    .map(id -> Image.builder().id(id).width(400).height(300).framing(LEFT).build()).toList();
        }
    });

    @Test
    void oneLookupReadsTheFramingsOfAllImagesOfThePage() {
        FramedImage first = images.of("/ctx/images/1", FIRST);
        FramedImage again = images.of("/ctx/images/1", FIRST);
        FramedImage second = images.of("/ctx/images/2", SECOND);
        assertThat(lookups).isEmpty();

        assertThat(first.rendition(1)).isEqualTo(ImageRendition.of(LEFT, 400, 300, 1));
        assertThat(second.rendition(2)).isEqualTo(ImageRendition.of(LEFT, 400, 300, 2));
        assertThat(again.rendition(0.75)).isEqualTo(ImageRendition.of(LEFT, 400, 300, 0.75));

        assertThat(lookups).hasSize(1);
        assertThat(lookups.getFirst()).containsExactly(FIRST, SECOND);
        assertThat(first.src()).isEqualTo("/ctx/images/1");
        assertThat(first).isEqualTo(again);
    }

    @Test
    void anImageAddedAfterTheFirstRenditionNeedsOneMoreLookupAndAKnownOneNone() {
        images.of("/ctx/images/1", FIRST).rendition(1);

        assertThat(images.of("/ctx/images/1", FIRST).rendition(1)).isNotNull();
        assertThat(lookups).hasSize(1);
        assertThat(images.of("/ctx/images/2", SECOND).rendition(1)).isNotNull();

        assertThat(lookups).hasSize(2);
        assertThat(lookups.getLast()).containsExactly(SECOND);
    }

    @Test
    void anExternalImageAndAMissingOneHaveNoRendition() {
        assertThat(images.of("https://example.org/a.png", null).rendition(1)).isNull();
        assertThat(lookups).isEmpty();

        FramedImage missing = images.of("/ctx/images/3", MISSING);
        assertThat(missing.rendition(1)).isNull();
        assertThat(missing.rendition(1)).isNull();
        assertThat(lookups).as("a missing image is looked up once").hasSize(1);
        assertThat(images.of(null, null)).isNull();
    }
}
