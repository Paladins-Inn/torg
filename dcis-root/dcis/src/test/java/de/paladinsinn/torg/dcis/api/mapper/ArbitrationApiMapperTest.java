/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.ArbitrationPartyDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationSubjectDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationWriteDto;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The conversions of the arbitration mapper: UTC instants, subjects, drafts, and applied changes. */
class ArbitrationApiMapperTest {
    private static final UUID ID = UUID.fromString("60000000-0000-4000-8000-0000000000a1");
    private static final UUID ONE = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID TWO = UUID.fromString("00000000-0000-4000-8000-000000000002");

    private final ArbitrationApiMapper mapper = new ArbitrationApiMapperImpl();

    @Test
    void timestampsLeaveInUtc() {
        assertThat(mapper.utc(null)).isNull();
        assertThat(mapper.utc(OffsetDateTime.parse("2027-01-15T19:00:00+01:00")))
                .isEqualTo(Instant.parse("2027-01-15T18:00:00Z"));
    }

    @Test
    void aSubjectSurvivesTheRoundTrip() {
        ArbitrationSubject subject = ArbitrationSubject.blocklistEntry(ID, ONE, TWO);

        ArbitrationSubjectDto dto = mapper.toSubject(subject);

        assertThat(dto.type()).isEqualTo(ArbitrationSubjectType.BLOCKLIST_ENTRY);
        assertThat(mapper.toSubject(dto)).isEqualTo(subject);
    }

    @Test
    void aDraftTakesNameClaimAndSubjectOnly() {
        Arbitration draft = mapper.toDraft(new ArbitrationWriteDto(7, "Name", debriefSubject(),
                "Claim", List.of(new ArbitrationPartyDto(ONE, null, ArbitrationPartyRole.WITNESS)), "Entry"));

        assertThat(draft.getName()).isEqualTo("Name");
        assertThat(draft.getClaim()).isEqualTo("Claim");
        assertThat(draft.getSubject()).isEqualTo(ArbitrationSubject.debrief(ID));
        assertThat(draft.getVersion()).isNull();
        assertThat(draft.getParties()).isEmpty();
    }

    @Test
    void aDraftWithoutSubjectHasNone() {
        assertThat(mapper.toDraft(new ArbitrationWriteDto(null, "Name", null, null, null, null)).getSubject())
                .isNull();
    }

    @Test
    void appliedChangesKeepTheStoredPartiesWithoutPartiesInTheBody() {
        Arbitration stored = Arbitration.builder().id(ID).version(2).name("Old").claim("Old claim")
                .subject(ArbitrationSubject.debrief(ID)).party(ArbitrationParty.of(ONE, ArbitrationPartyRole.CLAIMANT))
                .build();

        Arbitration kept = mapper.apply(new ArbitrationWriteDto(null, "New", null, "New claim", null, null), stored);
        Arbitration replaced = mapper.apply(new ArbitrationWriteDto(2, "New", null, "New claim",
                List.of(new ArbitrationPartyDto(TWO, "ignored", ArbitrationPartyRole.EXPERT)), null), stored);

        assertThat(kept.getVersion()).isNull();
        assertThat(kept.getName()).isEqualTo("New");
        assertThat(kept.getParties()).extracting(ArbitrationParty::getProfile).containsExactly(ONE);
        assertThat(replaced.getVersion()).isEqualTo(2);
        assertThat(replaced.getParties()).extracting(ArbitrationParty::getProfile).containsExactly(TWO);
        assertThat(replaced.getParties().iterator().next().getName()).isNull();
        assertThat(replaced.getSubject()).isEqualTo(ArbitrationSubject.debrief(ID));
    }

    private static ArbitrationSubjectDto debriefSubject() {
        return new ArbitrationSubjectDto(ArbitrationSubjectType.DEBRIEF, ID, null, null);
    }
}
