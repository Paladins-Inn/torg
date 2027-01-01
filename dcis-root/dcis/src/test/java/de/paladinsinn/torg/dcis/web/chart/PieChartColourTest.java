/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.chart;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PieChartColourTest {
    @Test
    void theLevelsAreRedBlueGreenAndGoldAndKeepTheirHatching() {
        var styles = List.of(PieChart.Style.LEVEL_1, PieChart.Style.LEVEL_2, PieChart.Style.LEVEL_3,
                PieChart.Style.LEVEL_4);

        assertThat(styles).extracting(PieChart.Style::colour)
                .containsExactly("#c62828", "#1565c0", "#2e7d32", "#d4a017");
        assertThat(styles).extracting(PieChart.Style::pattern).doesNotContain("").doesNotHaveDuplicates();
    }
}
