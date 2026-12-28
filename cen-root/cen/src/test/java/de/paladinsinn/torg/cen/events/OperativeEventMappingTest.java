/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.cen.domain.SourceKind;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The data of an operative as the event catalogue lists it (area {@code operative}, ADR-065): the portrait becomes the
 * title image URL of the source copy, for the editor only.
 */
class OperativeEventMappingTest {
    @Test
    void thePortraitOfAnOperativeBecomesTheImageUrlOfTheSource() {
        OperativeUpdatedV1 event = new OperativeUpdatedV1();
        event.setId(UUID.fromString("00000000-0000-4000-8000-0000000000c1"));
        event.setVersion(2);
        event.setCreated(OffsetDateTime.parse("2026-12-01T12:00:00Z"));
        event.setName("SYN Operative");
        event.setDescription("SYN public description.");
        event.setPortraitUrl("https://dcis.example.org/images/portrait");
        event.setXp(12);
        event.setFaction("delphi-council");
        assertThat(new DcisEventMapperImpl().toSource(event).name()).as("no consent, no data").isNull();
        event.setNewsConsent(true);

        var source = new DcisEventMapperImpl().toSource(event);

        assertThat(source.ref().kind()).isEqualTo(SourceKind.OPERATIVE);
        assertThat(source.imageUrl()).isEqualTo("https://dcis.example.org/images/portrait");
        assertThat(source.summary()).isEqualTo("SYN public description.");
        assertThat(source.factions()).containsExactly("delphi-council");
    }
}
