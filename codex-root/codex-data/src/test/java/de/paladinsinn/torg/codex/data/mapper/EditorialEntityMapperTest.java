/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.mapper;

import de.paladinsinn.torg.codex.data.model.Threat;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Verifies the hand-written special ability copy of {@link EditorialEntityMapper}. */
class EditorialEntityMapperTest {

    private final EditorialEntityMapper mapper = new EditorialEntityMapperImpl();

    @Test
    void specialAbilitiesReplaceTheRawAbilitiesInOrder() {
        final var source = mock(de.paladinsinn.torg.codex.domain.model.Threat.class);
        final Map<String, String> abilities = new LinkedHashMap<>();
        abilities.put("first", "raw-one");
        abilities.put("second", "raw-two");
        when(source.specialAbilities()).thenReturn(abilities);
        final Threat target = new Threat();
        target.getRawSpecialAbilities().put("stale", "raw-old");

        mapper.specialAbilities(source, target);

        assertThat(target.getRawSpecialAbilities()).containsExactly(
                Map.entry("first", "raw-one"), Map.entry("second", "raw-two"));
    }

    @Test
    void missingSpecialAbilitiesClearTheRawAbilities() {
        final var source = mock(de.paladinsinn.torg.codex.domain.model.Threat.class);
        when(source.specialAbilities()).thenReturn(null);
        final Threat target = new Threat();
        target.getRawSpecialAbilities().put("stale", "raw-old");

        mapper.specialAbilities(source, target);

        assertThat(target.getRawSpecialAbilities()).isEmpty();
    }
}
