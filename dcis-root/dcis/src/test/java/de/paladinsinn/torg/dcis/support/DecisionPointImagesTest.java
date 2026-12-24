/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The image of a decision point is a stored image of the shared image function (ADR-042, ADR-062): its id or its
 * address, with or without context path. Anything else adds the violation {@code violation.image-url}.
 */
class DecisionPointImagesTest {
    private static final UUID STORED = UUID.fromString("00000000-0000-4000-8000-00000000e101");

    private final ImageQuery query = mock(ImageQuery.class);
    private final DecisionPointImages images = new DecisionPointImages(query);

    @Test
    void aStoredImageIsChosenByItsIdOrItsAddress() {
        when(query.findById(STORED)).thenReturn(Optional.of(mock(Image.class)));
        List<Violation> violations = new ArrayList<>();

        assertThat(images.choose(STORED.toString(), violations)).contains(STORED);
        assertThat(images.choose(" /images/" + STORED + " ", violations)).contains(STORED);
        assertThat(images.choose("/ctx/images/" + STORED, violations)).contains(STORED);
        assertThat(violations).isEmpty();
        assertThat(images.exists(STORED)).isTrue();
    }

    @Test
    void blankChoosesNoImage() {
        List<Violation> violations = new ArrayList<>();

        assertThat(images.choose(null, violations)).isEmpty();
        assertThat(images.choose("  ", violations)).isEmpty();
        assertThat(violations).isEmpty();
        assertThat(images.exists(null)).isFalse();
    }

    @Test
    void unknownImagesExternalAddressesAndOtherTextsAreRefused() {
        List<Violation> violations = new ArrayList<>();

        assertThat(images.choose(UUID.randomUUID().toString(), violations)).isEmpty();
        assertThat(images.choose("https://images.test.invalid/images/" + STORED, violations)).isEmpty();
        assertThat(images.choose("a picture", violations)).isEmpty();
        assertThat(violations).containsExactly(Violation.of("image", Violation.IMAGE_URL),
                Violation.of("image", Violation.IMAGE_URL), Violation.of("image", Violation.IMAGE_URL));
    }

    @Test
    void theAddressCarriesTheContextPath() {
        assertThat(DecisionPointImages.url(STORED, "/ctx")).isEqualTo("/ctx/images/" + STORED);
        assertThat(DecisionPointImages.url(null, "/ctx")).isNull();
    }
}
