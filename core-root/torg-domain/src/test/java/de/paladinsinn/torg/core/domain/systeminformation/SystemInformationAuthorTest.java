/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.systeminformation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The author of a system information (ADR-059) is a stripped, bounded display name or absent. */
class SystemInformationAuthorTest {
    private static SystemInformation withAuthor(final String author) {
        return SystemInformation.builder().author(author).build();
    }

    @Test
    void stripsTheName() {
        assertThat(withAuthor("  Anna Admin ").getAuthor()).isEqualTo("Anna Admin");
    }

    @Test
    void aBlankOrMissingNameIsNoAuthor() {
        assertThat(withAuthor(null).getAuthor()).isNull();
        assertThat(withAuthor("   ").getAuthor()).isNull();
    }

    @Test
    void cutsAVeryLongName() {
        assertThat(withAuthor("x".repeat(500)).getAuthor()).hasSize(SystemInformation.MAX_AUTHOR_LENGTH);
        assertThat(withAuthor("x".repeat(SystemInformation.MAX_AUTHOR_LENGTH)).getAuthor())
                .hasSize(SystemInformation.MAX_AUTHOR_LENGTH);
    }

    @Test
    void theAuthorSurvivesToBuilder() {
        assertThat(withAuthor("Anna").toBuilder().build().getAuthor()).isEqualTo("Anna");
    }
}
