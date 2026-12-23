/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the derived cover URL of {@link Publication}. */
class PublicationTest {

    @Test
    void coverUrlIsBuiltFromThePrimaryProductId() {
        final Publication publication = new Publication();
        publication.setPrimaryProductId(12345);

        assertThat(publication.getCoverURL()).isEqualTo("https://www.drivethrurpg.com/images/3444/12345.jpg");
    }
}
