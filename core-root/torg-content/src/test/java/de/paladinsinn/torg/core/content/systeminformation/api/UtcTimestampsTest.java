/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UtcTimestampsTest {
    @Test
    void formatsInUtcWithSecondsAndZ() {
        assertThat(UtcTimestamps.format(OffsetDateTime.parse("2026-12-24T01:00:00.987+01:00")))
                .isEqualTo("2026-12-24T00:00:00Z");
        assertThat(UtcTimestamps.format(null)).isNull();
    }

    @Test
    void parsesOnlyUtcTimestamps() {
        assertThat(UtcTimestamps.parse("start", "2026-12-24T00:00:00Z"))
                .isEqualTo(OffsetDateTime.parse("2026-12-24T00:00:00Z"));
        assertThat(UtcTimestamps.parse("start", null)).isNull();
        assertThat(UtcTimestamps.parse("start", " ")).isNull();
        assertThatThrownBy(() -> UtcTimestamps.parse("end", "2026-12-24T00:00:00+01:00"))
                .isInstanceOfSatisfying(InvalidTimestampException.class,
                        exception -> assertThat(exception.field()).isEqualTo("end"));
        assertThatThrownBy(() -> UtcTimestamps.parse("start", "2026-13-24T00:00:00Z"))
                .isInstanceOf(InvalidTimestampException.class).hasMessageContaining("2026-13-24T00:00:00Z");
    }

    @Test
    void theExcerptCollapsesWhiteSpaceAndIsShort() {
        var shortMessage = SystemInformation.builder().texts(Map.of("en", "  Maintenance\n\non  Saturday ")).build();
        var longMessage = SystemInformation.builder().texts(Map.of("en", "x".repeat(200))).build();

        assertThat(SystemInformationExcerpts.of(shortMessage, "en")).isEqualTo("Maintenance on Saturday");
        assertThat(SystemInformationExcerpts.of(longMessage, "en")).hasSize(SystemInformationExcerpts.LENGTH)
                .endsWith("…");
        assertThat(SystemInformationExcerpts.of(shortMessage, "de")).isEmpty();
    }
}
