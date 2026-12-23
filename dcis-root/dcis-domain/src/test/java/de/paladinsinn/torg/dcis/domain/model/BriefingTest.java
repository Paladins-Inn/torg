/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BriefingTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final Clock LATER = Clock.fixed(Instant.parse("2026-12-22T08:00:00Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);
    private static final UUID MISSION = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID ALPHA = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BRAVO = UUID.fromString("00000000-0000-4000-8000-000000000002");
    /** The synthetic user profile of the commander. */
    static final UUID COMMANDER = UUID.fromString("90000000-0000-4000-8000-000000000001");
    /** The synthetic user profile of another user. */
    static final UUID SOMEONE = UUID.fromString("90000000-0000-4000-8000-000000000002");

    static Briefing draft() {
        return Briefing.builder()
                .mission(MISSION)
                .faction("syn-faction")
                .date(NOW.plusDays(7))
                .location("Synthetic table 1")
                .build();
    }

    @Test
    void asNewGivesAFreshIdTheCommanderAndAnEmptyTeam() {
        Briefing stored = draft().toBuilder().id(UUID.randomUUID()).version(3).commander(SOMEONE)
                .participant(OperativeParticipant.tentative(ALPHA)).deleted(NOW).build();

        Briefing created = stored.asNew(COMMANDER, LATER);

        assertThat(created.getId()).isNotNull().isNotEqualTo(stored.getId());
        assertThat(created.getVersion()).isNull();
        assertThat(created.getCommander()).isEqualTo(COMMANDER);
        assertThat(created.getTeam()).isEmpty();
        assertThat(created.getCreated()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(created.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(created.isDeleted()).isFalse();
        assertThat(created.getMission()).isEqualTo(MISSION);
        assertThat(created.toString()).contains("syn-faction");
    }

    @Test
    void detailsChangeFactionDateAndLocationOnly() {
        Briefing stored = draft().asNew(COMMANDER, CLOCK).withParticipant(
                OperativeParticipant.tentative(ALPHA), CLOCK).toBuilder().version(1).build();
        Briefing changes = Briefing.builder().id(UUID.randomUUID()).mission(UUID.randomUUID()).faction("syn-other")
                .commander(SOMEONE).date(NOW.plusDays(9)).location("Synthetic table 2").build();

        Briefing changed = stored.withDetailsOf(changes, LATER);

        assertThat(changed.getId()).isEqualTo(stored.getId());
        assertThat(changed.getVersion()).isEqualTo(1);
        assertThat(changed.getMission()).isEqualTo(MISSION);
        assertThat(changed.getCommander()).isEqualTo(COMMANDER);
        assertThat(changed.getTeam()).containsExactly(OperativeParticipant.tentative(ALPHA));
        assertThat(changed.getFaction()).isEqualTo("syn-other");
        assertThat(changed.getDate()).isEqualTo(NOW.plusDays(9));
        assertThat(changed.getLocation()).isEqualTo("Synthetic table 2");
        assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(changed).isEqualTo(stored).hasSameHashCodeAs(stored);
    }

    @Test
    void theTeamHoldsOneRegistrationPerOperative() {
        Briefing briefing = draft().asNew(COMMANDER, CLOCK)
                .withParticipant(OperativeParticipant.tentative(ALPHA), CLOCK)
                .withParticipant(OperativeParticipant.tentative(BRAVO), CLOCK);

        Briefing confirmed = briefing.withParticipant(
                OperativeParticipant.tentative(ALPHA).withStatus(ParticipationStatus.CONFIRMED), LATER);

        assertThat(confirmed.getTeam()).hasSize(2);
        assertThat(confirmed.participant(ALPHA)).map(OperativeParticipant::getStatus)
                .contains(ParticipationStatus.CONFIRMED);
        assertThat(confirmed.participant(BRAVO)).map(OperativeParticipant::getStatus)
                .contains(ParticipationStatus.TENTATIVE);
        assertThat(confirmed.participant(UUID.randomUUID())).isEmpty();
        assertThat(confirmed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(briefing.participant(ALPHA)).as("the original stays unchanged")
                .map(OperativeParticipant::getStatus).contains(ParticipationStatus.TENTATIVE);

        Briefing removed = confirmed.withoutParticipant(ALPHA, CLOCK);
        assertThat(removed.getTeam()).extracting(OperativeParticipant::getOperative).containsExactly(BRAVO);
        assertThat(removed.getModified()).isEqualTo(NOW);
    }

    @Test
    void onlyTheProfileOfTheCommanderCommands() {
        Briefing briefing = draft().asNew(COMMANDER, CLOCK);

        assertThat(briefing.isCommandedBy(COMMANDER)).isTrue();
        assertThat(briefing.isCommandedBy(SOMEONE)).isFalse();
        assertThat(briefing.isCommandedBy(UUID.randomUUID())).isFalse();
        assertThat(briefing.isCommandedBy(null)).isFalse();
        assertThat(draft().isCommandedBy(null)).as("nobody commands a briefing of the organisation").isFalse();
        assertThat(draft().isCommandedBy(COMMANDER)).isFalse();
    }

    @Test
    void deleteAndRestoreChangeOnlyTheLifecycle() {
        Briefing stored = draft().asNew(COMMANDER, CLOCK);

        Briefing deleted = stored.delete(LATER);
        Briefing restored = deleted.restore(CLOCK);

        assertThat(deleted.isDeleted()).isTrue();
        assertThat(deleted.getDeleted()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(deleted.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(restored.isDeleted()).isFalse();
        assertThat(restored.getModified()).isEqualTo(NOW);
    }

    @Test
    void aRegistrationStartsTentativeAndIsIdentifiedByItsOperative() {
        OperativeParticipant tentative = OperativeParticipant.tentative(ALPHA);
        OperativeParticipant declined = tentative.withStatus(ParticipationStatus.DECLINED);

        assertThat(tentative.getStatus()).isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(declined.getStatus()).isEqualTo(ParticipationStatus.DECLINED);
        assertThat(declined).isEqualTo(tentative).hasSameHashCodeAs(tentative);
        assertThat(declined).isNotEqualTo(OperativeParticipant.tentative(BRAVO));
        assertThat(declined.toString()).contains("DECLINED");
        assertThat(ParticipationStatus.valueOf("CONFIRMED")).isEqualTo(ParticipationStatus.CONFIRMED);
    }

    @Test
    void aNewBriefingSeeksFiveOperativesWithoutReservedPlacesAndTheDetailsChangeBoth() {
        Briefing stored = draft().asNew(COMMANDER, CLOCK);
        Briefing changes = draft().toBuilder().maxOperatives(8).reservedPlaces(3).build();

        Briefing changed = stored.withDetailsOf(changes, LATER);

        assertThat(stored.getMaxOperatives()).isEqualTo(Briefing.DEFAULT_MAX_OPERATIVES).isEqualTo(5);
        assertThat(stored.getReservedPlaces()).isZero();
        assertThat(changed.getMaxOperatives()).isEqualTo(8);
        assertThat(changed.getReservedPlaces()).isEqualTo(3);
    }

    @Test
    void onlyConfirmedRegistrationsAndReservedPlacesOccupyPlaces() {
        Briefing briefing = draft().toBuilder().maxOperatives(4).reservedPlaces(1).build()
                .withParticipant(OperativeParticipant.tentative(ALPHA), CLOCK)
                .withParticipant(OperativeParticipant.tentative(BRAVO).withStatus(ParticipationStatus.DECLINED),
                        CLOCK)
                .withParticipant(OperativeParticipant.tentative(UUID.randomUUID())
                        .withStatus(ParticipationStatus.CONFIRMED), CLOCK);

        assertThat(briefing.confirmedCount()).isEqualTo(1);
        assertThat(briefing.openPlaces()).isEqualTo(2);
        assertThat(briefing.isFull()).isFalse();

        Briefing full = briefing.withParticipant(
                OperativeParticipant.tentative(ALPHA).withStatus(ParticipationStatus.CONFIRMED), CLOCK)
                .withParticipant(OperativeParticipant.tentative(UUID.randomUUID())
                        .withStatus(ParticipationStatus.CONFIRMED), CLOCK);
        assertThat(full.confirmedCount()).isEqualTo(3);
        assertThat(full.openPlaces()).isZero();
        assertThat(full.isFull()).isTrue();

        Briefing overbooked = full.toBuilder().maxOperatives(2).build();
        assertThat(overbooked.openPlaces()).as("never negative").isZero();
        assertThat(overbooked.isFull()).isTrue();
    }

    @Test
    void anAddedOperativeIsConfirmedAndUsesUpOneReservedPlace() {
        Briefing briefing = draft().toBuilder().maxOperatives(3).reservedPlaces(1).build()
                .withParticipant(OperativeParticipant.tentative(ALPHA), CLOCK);

        // the owner of ALPHA consented by registering, the add is the consent of the commander
        Briefing upgraded = briefing.withAddedParticipant(
                briefing.participant(ALPHA).orElseThrow().withConsent(false, true), LATER);
        Briefing added = upgraded.withAddedParticipant(OperativeParticipant.registered(BRAVO, true, true), CLOCK);

        assertThat(upgraded.participant(ALPHA)).map(OperativeParticipant::getStatus)
                .contains(ParticipationStatus.CONFIRMED);
        assertThat(upgraded.getTeam()).hasSize(1);
        assertThat(upgraded.getReservedPlaces()).isZero();
        assertThat(upgraded.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(added.participant(BRAVO)).map(OperativeParticipant::getStatus)
                .contains(ParticipationStatus.CONFIRMED);
        assertThat(added.getReservedPlaces()).as("never negative").isZero();
        assertThat(added.confirmedCount()).isEqualTo(2);
        assertThat(added.openPlaces()).isEqualTo(1);
    }

    @Test
    void anAddedOperativeWithoutTheConsentOfItsOwnerUsesUpTheReservedPlaceAtOnce() {
        Briefing briefing = draft().toBuilder().maxOperatives(3).reservedPlaces(1).build();

        Briefing added = briefing.withAddedParticipant(OperativeParticipant.registered(ALPHA, false, true), CLOCK);

        assertThat(added.participant(ALPHA)).map(OperativeParticipant::getStatus)
                .contains(ParticipationStatus.TENTATIVE);
        assertThat(added.getReservedPlaces()).isZero();
        assertThat(added.confirmedCount()).isZero();
        assertThat(added.openPlaces()).as("the reserved place became an open place").isEqualTo(3);
    }
}
