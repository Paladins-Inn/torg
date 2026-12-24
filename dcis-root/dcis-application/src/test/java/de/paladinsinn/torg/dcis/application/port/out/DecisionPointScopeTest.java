/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class DecisionPointScopeTest {
    private static final OffsetDateTime FROM = OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime TO = FROM.plusDays(30);

    @Test
    void theScopeOfAPointIsItsWindowAndItsFactions() {
        DecisionPoint point = DecisionPoint.builder().earliestStart(FROM).target(TO).faction("syn-alpha").build();

        assertThat(DecisionPointScope.of(point)).isEqualTo(new DecisionPointScope(FROM, TO, Set.of("syn-alpha")));
    }

    @Test
    void aScopeHasAWindowAndAtLeastOneFaction() {
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointScope(null, TO, Set.of("syn-alpha")));
        assertThatNullPointerException().isThrownBy(() -> new DecisionPointScope(FROM, null, Set.of("syn-alpha")));
        assertThatIllegalArgumentException().isThrownBy(() -> new DecisionPointScope(FROM, TO, Set.of()));
    }
}
