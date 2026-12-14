/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SlugLabelsTest {
    @Test
    void humanizesSlugs() {
        assertThat(SlugLabels.humanize("core-earth")).isEqualTo("Core Earth");
        assertThat(SlugLabels.humanize("aysle")).isEqualTo("Aysle");
        assertThat(SlugLabels.humanize("nile_empire x")).isEqualTo("Nile Empire X");
        assertThat(SlugLabels.humanize("-lead--trail-")).isEqualTo("Lead Trail");
    }

    @Test
    void nullAndBlankSlugsAreEmpty() {
        assertThat(SlugLabels.humanize(null)).isEmpty();
        assertThat(SlugLabels.humanize("  ")).isEmpty();
    }

    @Test
    void utilityClassCanBeInstantiatedReflectivelyOnlyForCoverage() throws Exception {
        var constructor = SlugLabels.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertThat(constructor.newInstance()).isNotNull();
    }
}
