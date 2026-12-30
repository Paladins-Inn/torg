/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The version of the declaration of the consent of an operative in the copy of Core Earth News (ADR-041, ADR-065): it
 * tells whether the consent covers the processing by an AI service, and its first value or a later version changes no
 * text of an editor.
 */
class ConsentDeclarationTest {
    private static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");
    private static final SourceRef OPERATIVE = new SourceRef(SourceKind.OPERATIVE,
            UUID.fromString("0a000000-0000-4000-8000-0000000000d1"));

    private static SourceObject.SourceObjectBuilder operative() {
        return SourceObject.builder().ref(OPERATIVE).version(3).name("Syn Runner").summary("Syn text").xp(12)
                .newsConsent(true).factions(Set.of("syn-alpha")).ced(LocalDate.of(2018, 3, 1)).created(NOW);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {"2026-12-28, false", "2026-12-29, false", "2026-12-31, true",
            "2027-01-15, true", "-, false"})
    void onlyTheVersion20261231AndLaterCoverTheAiProcessing(final String declaration, final boolean covered) {
        assertThat(operative().newsConsentDeclaration(declaration).build().coversAiProcessing()).isEqualTo(covered);
    }

    @Test
    void withoutAConsentThereIsNoDeclarationAndNoAiProcessing() {
        SourceObject withdrawn = operative().newsConsent(false).newsConsentDeclaration("2026-12-31").build();
        SourceObject removed = operative().newsConsentDeclaration("2026-12-31").pseudonymized(true).deleted(NOW).build();
        SourceObject mission = SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, UUID.randomUUID()))
                .newsConsentDeclaration("2026-12-31").newsConsent(true).build();

        assertThat(withdrawn.newsConsentDeclaration()).isNull();
        assertThat(withdrawn.coversAiProcessing()).isFalse();
        assertThat(removed.newsConsentDeclaration()).isNull();
        assertThat(removed.coversAiProcessing()).isFalse();
        assertThat(mission.coversAiProcessing()).as("only operatives have a consent").isFalse();
        assertThat(SourceObject.AI_PROCESSING_DECLARATION).isEqualTo("2026-12-31");
    }

    @Test
    void theFingerprintOfACopyWithoutDeclarationStaysTheSame() {
        SourceObject before = operative().build();

        assertThat(before.fingerprint()).as("the fingerprint of the fields of version 1.0.0")
                .isEqualTo(formerFingerprint(before));
        assertThat(operative().newsConsentDeclaration("2026-12-31").build().fingerprint())
                .isNotEqualTo(before.fingerprint())
                .isNotEqualTo(operative().newsConsentDeclaration("2026-12-29").build().fingerprint());
    }

    /** The canonical form of the fingerprint as Core Earth News 1.0.0 computed it. */
    static String formerFingerprint(final SourceObject source) {
        StringBuilder canonical = new StringBuilder();
        for (Object value : new Object[]{source.ref().kind(), source.ref().id(), source.version(), source.name(),
                source.summary(), source.longText(), String.join(",", new java.util.TreeSet<>(source.factions())),
                source.ced(), source.cedAssigned(), source.happened(), source.imageUrl(), source.imageId(),
                source.outcome(), source.xp(), source.pseudonymized(), source.newsConsent(), source.dcisPublished(),
                source.rated(), source.created(), source.modified(), source.deleted()}) {
            canonical.append(value).append('\u001f');
        }
        return java.util.HexFormat.of().formatHex(SourceObject.digest("SHA-256")
                .digest(canonical.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test
    void theFirstOrAnotherVersionOfAConsentThatGoesOnChangesNoText() {
        SourceObject stored = operative().build();
        SourceObject declared = operative().version(4).modified(NOW).newsConsentDeclaration("2026-12-29").build();
        SourceObject renewed = declared.toBuilder().version(5).newsConsentDeclaration("2026-12-31").build();

        assertThat(declared.onlyAddsData(stored)).isTrue();
        assertThat(renewed.onlyAddsData(declared)).isTrue();
        assertThat(renewed.toBuilder().name("Syn Renamed").build().onlyAddsData(declared)).isFalse();
        assertThat(stored.toBuilder().version(4).build().onlyAddsData(stored)).as("nothing added").isFalse();
    }

    @Test
    void theCedFilledLikeBeforeAddsDataOnly() {
        SourceObject open = SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, UUID.randomUUID()))
                .version(1).name("Syn Mission").build();
        SourceObject assigned = open.toBuilder().ced(LocalDate.of(2018, 3, 1)).cedAssigned(true).build();
        SourceObject sent = open.toBuilder().version(2).ced(LocalDate.of(2018, 3, 2)).build();

        assertThat(sent.onlyAddsData(open)).isTrue();
        assertThat(sent.onlyAddsData(assigned)).isTrue();
        assertThat(assigned.toBuilder().version(2).cedAssigned(false).build().onlyAddsData(assigned))
                .as("the DCIS sends the assigned CED").isTrue();
        assertThat(sent.toBuilder().ced(LocalDate.of(2018, 3, 3)).build().onlyAddsData(sent))
                .as("a CED of the DCIS is no longer open").isFalse();
    }
}
