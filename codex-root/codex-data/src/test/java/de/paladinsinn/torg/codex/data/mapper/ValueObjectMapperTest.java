/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.mapper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the hand-written clearance level conversions of {@link ValueObjectMapper}. */
class ValueObjectMapperTest {

    private final ValueObjectMapper mapper = new ValueObjectMapperImpl();

    @Test
    void nullClearanceLevelsStayNull() {
        assertThat(mapper.toDomain((de.paladinsinn.torg.codex.data.model.ClearanceLevel) null)).isNull();
        assertThat(mapper.toEntity((de.paladinsinn.torg.core.domain.rules.ClearanceLevel) null)).isNull();
    }

    @ParameterizedTest
    @EnumSource(de.paladinsinn.torg.codex.data.model.ClearanceLevel.class)
    void clearanceLevelsConvertByNameInBothDirections(de.paladinsinn.torg.codex.data.model.ClearanceLevel level) {
        final var domain = mapper.toDomain(level);

        assertThat(domain.name()).isEqualTo(level.name());
        assertThat(mapper.toEntity(domain)).isEqualTo(level);
    }
}
