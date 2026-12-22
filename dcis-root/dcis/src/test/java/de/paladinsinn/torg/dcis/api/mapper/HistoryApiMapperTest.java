/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.HistoryEntryDto;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The history entry of the REST API names its creator by the id and the name of the user profile (ADR-056). */
class HistoryApiMapperTest {
    private static final UUID CREATOR = UUID.fromString("90000000-0000-4000-8000-000000000003");
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 1, 10, 30, 0, 0, ZoneOffset.UTC);

    private final HistoryApiMapper mapper = new HistoryApiMapperImpl();

    @Test
    void theCreatorIsTheIdAndTheNameOfTheProfile() {
        HistoryEntry entry = HistoryEntry.builder().ownerType(HistoryOwnerType.REPORT).ownerId(UUID.randomUUID())
                .creator(CREATOR).creatorName("Test Commander").type(HistoryType.PRIVATE).data("Synthetic note")
                .created(NOW).modified(NOW).build();

        HistoryEntryDto dto = mapper.toDto(entry);

        assertThat(dto.id()).isEqualTo(entry.getId());
        assertThat(dto.type()).isEqualTo("private");
        assertThat(dto.creator()).isEqualTo(CREATOR);
        assertThat(dto.creatorName()).isEqualTo("Test Commander");
        assertThat(dto.data()).isEqualTo("Synthetic note");
        assertThat(dto.deleted()).isNull();
    }

    @Test
    void anEntryOfTheOrganisationOrOfAHiddenCreatorHasNoCreator() {
        HistoryEntry organisation = HistoryEntry.builder().ownerType(HistoryOwnerType.OPERATIVE)
                .ownerId(UUID.randomUUID()).data("Removed by pseudonymization").created(NOW).build();
        HistoryEntry unnamed = organisation.toBuilder().creator(CREATOR).build();

        assertThat(mapper.toDto(organisation).creator()).isNull();
        assertThat(mapper.toDto(organisation).creatorName()).isNull();
        assertThat(mapper.toDto(unnamed).creator()).isEqualTo(CREATOR);
        assertThat(mapper.toDto(unnamed).creatorName()).isNull();
        assertThat(mapper.toDto(null)).isNull();
    }
}
