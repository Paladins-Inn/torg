/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The REST DTOs carry the author (ADR-059, contract version 1.1.0). */
class SystemInformationDtoMapperAuthorTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-24T12:00:00Z");
    private final SystemInformationDtoMapper mapper = new SystemInformationDtoMapperImpl();

    private static SystemInformation message(final String author) {
        return SystemInformation.builder().id(UUID.randomUUID()).texts(Map.of("en", "Text")).created(NOW)
                .modified(NOW).author(author).build();
    }

    @Test
    void detailAndSummaryCarryTheAuthor() {
        assertThat(mapper.toDetail(message("Anna Admin"), NOW).author()).isEqualTo("Anna Admin");
        assertThat(mapper.toSummary(message("Anna Admin"), "en").author()).isEqualTo("Anna Admin");
    }

    @Test
    void anOlderMessageHasNoAuthor() {
        assertThat(mapper.toDetail(message(null), NOW).author()).isNull();
    }
}
