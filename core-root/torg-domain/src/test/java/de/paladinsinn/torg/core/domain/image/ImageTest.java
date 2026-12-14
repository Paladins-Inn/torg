/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.image;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ImageTest {
    private final UUID id = UUID.randomUUID();
    private final Image image = Image.builder().id(id).owner("jane").contentType("image/png").size(3)
            .sha256("abc").created(OffsetDateTime.parse("2026-12-14T10:00:00Z")).data(new byte[] {1, 2, 3}).build();

    @Test
    void exposesItsFields() {
        assertThat(image.getId()).isEqualTo(id);
        assertThat(image.getOwner()).isEqualTo("jane");
        assertThat(image.getContentType()).isEqualTo("image/png");
        assertThat(image.getSize()).isEqualTo(3);
        assertThat(image.getSha256()).isEqualTo("abc");
        assertThat(image.getCreated()).isEqualTo(OffsetDateTime.parse("2026-12-14T10:00:00Z"));
        assertThat(image.getData()).containsExactly(1, 2, 3);
    }

    @Test
    void identityIsTheId() {
        assertThat(image.toBuilder().owner("john").build()).isEqualTo(image).hasSameHashCodeAs(image);
        assertThat(image.toBuilder().id(UUID.randomUUID()).build()).isNotEqualTo(image);
    }

    @Test
    void toStringOmitsTheBinaryData() {
        assertThat(image.toString()).contains(id.toString(), "jane", "image/png").doesNotContain("data");
    }
}
