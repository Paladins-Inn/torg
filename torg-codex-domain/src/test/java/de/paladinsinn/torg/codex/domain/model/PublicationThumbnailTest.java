/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PublicationThumbnailTest {

    private static final int CORE_RULEBOOK_ID = 216248;
    private static final int ARBITRARY_UNREGISTERED_ID = 99999991;
    private static final int ALTERNATE_ID = 333333;

    @Test
    void derivesLocalCoverUrlForCoreRulebook() {
        Publication pub = publication(CORE_RULEBOOK_ID, Set.of(CORE_RULEBOOK_ID, ALTERNATE_ID));

        assertThat(pub.coverURL()).isEqualTo("/covers/216248.webp");
    }

    @Test
    void derivesLocalCoverUrlForArbitraryPositiveIdUsingPrimaryIdOnly() {
        Publication pub = publication(ARBITRARY_UNREGISTERED_ID, Set.of(ALTERNATE_ID, ARBITRARY_UNREGISTERED_ID));

        assertThat(pub.coverURL()).isEqualTo("/covers/99999991.webp");
        assertThat(pub.productUrl())
                .isEqualTo("https://www.drivethrurpg.com/product/99999991");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -42})
    void returnsNullCoverAndProductUrlForNonpositivePrimaryId(final int primaryId) {
        Publication pub = publication(primaryId, Set.of(ALTERNATE_ID));

        assertThat(pub.coverURL()).isNull();
        assertThat(pub.productUrl()).isNull();
    }

    private static Publication publication(final int primaryProductId, final Set<Integer> productIds) {
        return new Publication(
                UUID.fromString("7cbda2b8-1812-51b6-840a-3b039bcb99c8"),
                "test-publication",
                "Test Publication",
                primaryProductId,
                null,
                productIds
        );
    }
}
