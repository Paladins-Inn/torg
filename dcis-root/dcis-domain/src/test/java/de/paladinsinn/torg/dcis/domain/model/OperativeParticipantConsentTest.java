/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The consents of the owner and of the commander to a registration of a briefing ({@link OperativeParticipant}) and of
 * a report ({@link OperativeReportDebrief}).
 */
class OperativeParticipantConsentTest {
    private static final UUID ALPHA = UUID.fromString("00000000-0000-4000-8000-000000000001");

    @Test
    void aRegistrationWithoutConsentDataCountsAsRegisteredByTheOwner() {
        OperativeParticipant participant = OperativeParticipant.tentative(ALPHA);
        OperativeReportDebrief member = OperativeReportDebrief.tentative(ALPHA);

        assertThat(participant.isOwnerConsent()).isTrue();
        assertThat(participant.isCommanderConsent()).isFalse();
        assertThat(participant.getStatus()).isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(member.isOwnerConsent()).isTrue();
        assertThat(member.isCommanderConsent()).isFalse();
        assertThat(member.getStatus()).isEqualTo(ParticipationStatus.TENTATIVE);
    }

    @Test
    void aRegistrationIsConfirmedWhenBothSidesConsented() {
        assertThat(OperativeParticipant.registered(ALPHA, true, true).getStatus())
                .isEqualTo(ParticipationStatus.CONFIRMED);
        assertThat(OperativeParticipant.registered(ALPHA, true, false).getStatus())
                .isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(OperativeParticipant.registered(ALPHA, false, true).getStatus())
                .isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(OperativeParticipant.registered(ALPHA, false, false).getStatus())
                .isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(OperativeReportDebrief.registered(ALPHA, true, true).getStatus())
                .isEqualTo(ParticipationStatus.CONFIRMED);
        assertThat(OperativeReportDebrief.registered(ALPHA, false, true).getStatus())
                .isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(OperativeReportDebrief.registered(ALPHA, true, false).getStatus())
                .isEqualTo(ParticipationStatus.TENTATIVE);
    }

    @Test
    void aConsentAddsToTheConsentsGivenBefore() {
        OperativeParticipant byCommander = OperativeParticipant.registered(ALPHA, false, true);

        OperativeParticipant again = byCommander.withConsent(false, false);
        OperativeParticipant confirmed = byCommander.withConsent(true, false);

        assertThat(OperativeParticipant.tentative(ALPHA).withConsent(true, false).getStatus())
                .as("the owner consents once only").isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(again.isCommanderConsent()).isTrue();
        assertThat(again.isOwnerConsent()).isFalse();
        assertThat(again.getStatus()).isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(confirmed.isOwnerConsent()).isTrue();
        assertThat(confirmed.isCommanderConsent()).isTrue();
        assertThat(confirmed.getStatus()).isEqualTo(ParticipationStatus.CONFIRMED);
    }

    @Test
    void theCommanderConfirmsARegistrationOfTheOwner() {
        OperativeParticipant participant = OperativeParticipant.tentative(ALPHA).withConsent(false, true);
        OperativeReportDebrief member = OperativeReportDebrief.tentative(ALPHA).withConsent(false, true);

        assertThat(participant.getStatus()).isEqualTo(ParticipationStatus.CONFIRMED);
        assertThat(member.getStatus()).isEqualTo(ParticipationStatus.CONFIRMED);
    }

    @Test
    void aReportRegistrationOfTheCommanderWaitsForTheOwner() {
        OperativeReportDebrief member = OperativeReportDebrief.registered(ALPHA, false, true).withConsent(false, false);

        assertThat(member.getStatus()).isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(member.isOwnerConsent()).isFalse();
        assertThat(member.isCommanderConsent()).isTrue();
    }

    @Test
    void aConsentToAReportRegistrationKeepsTheDebrief() {
        OperativeReportDebrief member = OperativeReportDebrief.registered(ALPHA, false, false)
                .withDebrief("Synthetic.", ReportSuccess.GOOD);

        OperativeReportDebrief owner = member.withConsent(true, false);
        OperativeReportDebrief both = owner.withConsent(false, true);

        assertThat(owner.getStatus()).isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(owner.isOwnerConsent()).isTrue();
        assertThat(owner.isCommanderConsent()).isFalse();
        assertThat(both.getStatus()).isEqualTo(ParticipationStatus.CONFIRMED);
        assertThat(both.getDescription()).isEqualTo("Synthetic.");
        assertThat(both.getSuccess()).isEqualTo(ReportSuccess.GOOD);
    }

    @Test
    void aJudgeOrAnAdminConfirmsWithBothConsents() {
        OperativeParticipant participant = OperativeParticipant.registered(ALPHA, false, false).confirmed();
        OperativeReportDebrief member = OperativeReportDebrief.registered(ALPHA, false, false).confirmed();

        assertThat(participant.getStatus()).isEqualTo(ParticipationStatus.CONFIRMED);
        assertThat(participant.isOwnerConsent()).isTrue();
        assertThat(participant.isCommanderConsent()).isTrue();
        assertThat(member.getStatus()).isEqualTo(ParticipationStatus.CONFIRMED);
        assertThat(member.isOwnerConsent()).isTrue();
        assertThat(member.isCommanderConsent()).isTrue();
    }

    @Test
    void aDeclineTakesBackBothConsents() {
        OperativeParticipant participant = OperativeParticipant.registered(ALPHA, true, true).declined();
        OperativeReportDebrief member = OperativeReportDebrief.registered(ALPHA, true, true)
                .withDebrief("Synthetic.", ReportSuccess.GOOD).declined();

        assertThat(participant.getStatus()).isEqualTo(ParticipationStatus.DECLINED);
        assertThat(participant.isOwnerConsent()).isFalse();
        assertThat(participant.isCommanderConsent()).isFalse();
        assertThat(member.getStatus()).isEqualTo(ParticipationStatus.DECLINED);
        assertThat(member.isOwnerConsent()).isFalse();
        assertThat(member.isCommanderConsent()).isFalse();
        assertThat(member.getDescription()).as("the service decides about the debrief").isEqualTo("Synthetic.");
    }

    @Test
    void aResetNeedsTheCommanderAgainAndKeepsTheOwnerConsent() {
        OperativeParticipant reset = OperativeParticipant.registered(ALPHA, true, true).withoutCommanderConsent();

        assertThat(reset.getStatus()).isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(reset.isOwnerConsent()).isTrue();
        assertThat(reset.isCommanderConsent()).isFalse();
        OperativeReportDebrief member = OperativeReportDebrief.registered(ALPHA, true, true)
                .withDebrief("Synthetic.", ReportSuccess.GOOD).withoutCommanderConsent();
        assertThat(member.getStatus()).isEqualTo(ParticipationStatus.TENTATIVE);
        assertThat(member.isOwnerConsent()).isTrue();
        assertThat(member.isCommanderConsent()).isFalse();
        assertThat(member.getDescription()).isEqualTo("Synthetic.");
    }
}
