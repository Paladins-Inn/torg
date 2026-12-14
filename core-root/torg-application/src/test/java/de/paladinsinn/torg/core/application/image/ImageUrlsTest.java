/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ImageUrlsTest {
    private final UUID id = UUID.randomUUID();

    @Test
    void roundTrips() {
        assertThat(ImageUrls.urlOf(id)).isEqualTo("/images/" + id);
        assertThat(ImageUrls.idOf(ImageUrls.urlOf(id))).contains(id);
    }

    @Test
    void acceptsOnlyExactlyTheImageUrl() {
        assertThat(ImageUrls.idOf(null)).isEmpty();
        assertThat(ImageUrls.idOf("https://example.org/images/" + id)).isEmpty();
        assertThat(ImageUrls.idOf("/images/" + id + "/x")).isEmpty();
        assertThat(ImageUrls.idOf("/images/" + id + "?x=1")).isEmpty();
        assertThat(ImageUrls.idOf("/images/not-a-uuid")).isEmpty();
        assertThat(ImageUrls.idOf("")).isEmpty();
    }

    @Test
    void utilityClassCanBeInstantiatedReflectivelyOnlyForCoverage() throws Exception {
        var constructor = ImageUrls.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertThat(constructor.newInstance()).isNotNull();
    }
}
