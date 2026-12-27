/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SourceObjectTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");

    private static SourceObject of(final SourceKind kind) {
        return SourceObject.builder().ref(new SourceRef(kind, UUID.randomUUID())).version(1).name("SYN").build();
    }

    @Test
    void theKeyIsMandatoryAndTheFactionsAreCopied() {
        assertThatThrownBy(() -> SourceObject.builder().build()).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SourceRef(null, UUID.randomUUID())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SourceRef(SourceKind.MISSION, null)).isInstanceOf(NullPointerException.class);

        assertThat(of(SourceKind.MISSION).factions()).isEmpty();
        assertThat(of(SourceKind.MISSION).toBuilder().factions(Set.of("b", "a")).build().factions())
                .containsExactlyInAnyOrder("a", "b");
    }

    @Test
    void onlyPublicObjectsOfTheTickerKindsArePublicInTheDcis() {
        SourceObject mission = of(SourceKind.MISSION);
        assertThat(mission.isPublicInDcis(NOW)).isFalse();
        assertThat(mission.toBuilder().dcisPublished(false).build().isPublicInDcis(NOW)).isFalse();
        assertThat(mission.toBuilder().dcisPublished(true).build().isPublicInDcis(NOW)).isTrue();
        assertThat(mission.toBuilder().dcisPublished(true).deleted(NOW).build().isPublicInDcis(NOW)).isFalse();

        SourceObject point = of(SourceKind.DECISION_POINT);
        assertThat(point.isPublicInDcis(NOW)).isFalse();
        assertThat(point.toBuilder().rated(NOW).build().isPublicInDcis(NOW)).isTrue();

        SourceObject note = of(SourceKind.NOTE_TO_OPERATIVES);
        assertThat(note.isPublicInDcis(NOW)).isFalse();
        assertThat(note.toBuilder().happened(NOW).build().isPublicInDcis(NOW)).isTrue();
        assertThat(note.toBuilder().happened(NOW.plusSeconds(1)).build().isPublicInDcis(NOW)).isFalse();

        assertThat(of(SourceKind.REPORT).toBuilder().happened(NOW).build().isPublicInDcis(NOW)).isFalse();
        assertThat(of(SourceKind.OPERATIVE).isDeleted()).isFalse();
    }

    @Test
    void anEditorLinksDecisionPointsPublicObjectsAndObjectsOfTheOwnFactions() {
        Set<String> own = Set.of("synthetic-faction");
        SourceObject report = of(SourceKind.REPORT).toBuilder().factions(Set.of("other-faction")).build();

        assertThat(report.isLinkableFor(own, NOW)).isFalse();
        assertThat(report.toBuilder().factions(Set.of("synthetic-faction")).build().isLinkableFor(own, NOW)).isTrue();
        assertThat(of(SourceKind.DECISION_POINT).isLinkableFor(Set.of(), NOW)).isTrue();
        assertThat(of(SourceKind.MISSION).toBuilder().dcisPublished(true).build().isLinkableFor(Set.of(), NOW))
                .isTrue();
        assertThat(of(SourceKind.DECISION_POINT).toBuilder().deleted(NOW).build().isLinkableFor(own, NOW)).isFalse();
    }

    @Test
    void theFingerprintChangesWithEveryFieldAndIgnoresTheOrderOfTheFactions() {
        SourceObject object = of(SourceKind.REPORT).toBuilder().factions(Set.of("a", "b")).build();

        assertThat(object.fingerprint()).hasSize(64).isEqualTo(object.toBuilder().build().fingerprint())
                .isEqualTo(object.toBuilder().factions(Set.of("b", "a")).build().fingerprint())
                .isNotEqualTo(object.toBuilder().name("other").build().fingerprint())
                .isNotEqualTo(object.toBuilder().version(2).build().fingerprint())
                .isNotEqualTo(object.toBuilder().deleted(NOW).build().fingerprint());
    }

    @Test
    void aMissingDigestAlgorithmIsAnIllegalState() {
        assertThat(SourceObject.digest("SHA-256")).isNotNull();
        assertThatThrownBy(() -> SourceObject.digest("NO-SUCH-ALGORITHM")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void theRecordNeedsSourceAndTime() {
        SourceObject object = of(SourceKind.MISSION);

        assertThat(new SourceRecord(object, NOW).received()).isEqualTo(NOW);
        assertThatThrownBy(() -> new SourceRecord(null, NOW)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SourceRecord(object, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void theKindsKnowTheirAreaTickerAndCampaign() {
        assertThat(SourceKind.NOTE_TO_OPERATIVES.area()).isEqualTo("note-to-operatives");
        assertThat(SourceKind.values()).filteredOn(SourceKind::isTickerKind)
                .containsExactly(SourceKind.NOTE_TO_OPERATIVES, SourceKind.MISSION, SourceKind.DECISION_POINT);
        assertThat(SourceKind.values()).filteredOn(SourceKind::isCampaignWide)
                .containsExactly(SourceKind.DECISION_POINT);
    }

    @Test
    void thePersonIsRemovedFromAPseudonymisedAndRetiredOperativeOnly() {
        SourceObject operative = of(SourceKind.OPERATIVE);

        assertThat(operative.isPersonRemoved()).isFalse();
        assertThat(operative.toBuilder().pseudonymized(false).deleted(NOW).build().isPersonRemoved()).isFalse();
        assertThat(operative.toBuilder().pseudonymized(true).build().isPersonRemoved()).isFalse();
        assertThat(operative.toBuilder().pseudonymized(true).deleted(NOW).build().isPersonRemoved()).isTrue();
        assertThat(operative.toBuilder().pseudonymized(true).build().fingerprint())
                .isNotEqualTo(operative.fingerprint());
    }
}
