/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** The ownership of images by the ID of the user profile, with the transitional user name (ADR-042). */
class ImageCallerTest {
    private static final String PROFILE = "0f000000-0000-4000-8000-000000000001";
    private static final String OTHER = "0f000000-0000-4000-8000-000000000002";

    @Test
    void aProfileOwnsItsImagesOnly() {
        ImageCaller caller = new ImageCaller(PROFILE, false);

        assertThat(caller.uploadOwner()).isEqualTo(PROFILE);
        assertThat(caller.owns(PROFILE)).isTrue();
        assertThat(caller.owns(OTHER)).isFalse();
        assertThat(caller.owns("syn-user")).as("no transitional name").isFalse();
        assertThat(caller.owns(ImageCaller.NOBODY)).isFalse();
        assertThat(caller.owns(null)).isFalse();
        assertThat(caller.forOwnUpload()).isSameAs(caller);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", ImageCaller.NOBODY})
    void aCallerWithoutAProfileOwnsNothing(final String ownerId) {
        ImageCaller caller = new ImageCaller(ownerId, "syn-user", false);

        assertThat(caller.ownerId()).isNull();
        assertThat(caller.uploadOwner()).isEqualTo(ImageCaller.NOBODY);
        assertThat(caller.owns(ImageCaller.NOBODY)).as("not even the images of another caller without a profile")
                .isFalse();
        assertThat(caller.owns("syn-user")).isFalse();
        assertThat(caller.owns(null)).isFalse();
        assertThat(caller.forOwnUpload()).isEqualTo(new ImageCaller(null, true));
    }

    @Test
    void theCurrentUserNameCountsDuringTheTransition() {
        ImageCaller caller = new ImageCaller(PROFILE, "syn-user", false);

        assertThat(caller.uploadOwner()).as("a new upload never stores the name").isEqualTo(PROFILE);
        assertThat(caller.owns("syn-user")).isTrue();
        assertThat(caller.owns("Syn-User")).isFalse();
        assertThat(new ImageCaller(PROFILE, ImageCaller.NOBODY, false).owns(ImageCaller.NOBODY)).isFalse();
    }

    @Test
    void aUserNameInTheFormOfAnIdNeverOwnsTheImagesOfThatProfile() {
        assertThat(new ImageCaller(PROFILE, OTHER, false).owns(OTHER)).isFalse();
        assertThat(new ImageCaller(PROFILE, OTHER, false).legacyName()).as("so nothing is released by it either").isNull();
    }
}
