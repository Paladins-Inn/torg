/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.Report;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLAIMANT_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.RESPONDENT_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.WITNESS_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.arbitration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Who is involved in the subject of a new arbitration and who is challenged (ADR-060).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ArbitrationSubjectsTest {
    @Mock
    private ArbitrationPersistencePort arbitrations;
    @Mock
    private DebriefPersistencePort debriefs;
    @Mock
    private BriefingPersistencePort briefings;
    @Mock
    private ReportPersistencePort reports;
    @Mock
    private OperativePersistencePort operatives;

    private ArbitrationSubjects subjects;
    private Operative ofClaimant;
    private Operative ofWitness;
    private Operative ofNobody;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        subjects = new ArbitrationSubjects(arbitrations, debriefs, briefings, reports, operatives);
        ofClaimant = ServiceFixtures.operative(CLAIMANT_ID, ServiceFixtures.ALPHA);
        ofWitness = ServiceFixtures.operative(WITNESS_ID, ServiceFixtures.ALPHA);
        ofNobody = ServiceFixtures.operative(null, ServiceFixtures.ALPHA);
        List<Operative> all = List.of(ofClaimant, ofWitness, ofNobody);
        when(operatives.findByIds(any())).thenAnswer(call -> all.stream()
                .filter(operative -> ((Collection<UUID>) call.getArgument(0)).contains(operative.getId())).toList());
    }

    @Test
    void theConstructorRejectsMissingCollaborators() {
        assertThatNullPointerException().isThrownBy(
                () -> new ArbitrationSubjects(null, debriefs, briefings, reports, operatives));
        assertThatNullPointerException().isThrownBy(
                () -> new ArbitrationSubjects(arbitrations, null, briefings, reports, operatives));
        assertThatNullPointerException().isThrownBy(
                () -> new ArbitrationSubjects(arbitrations, debriefs, null, reports, operatives));
        assertThatNullPointerException().isThrownBy(
                () -> new ArbitrationSubjects(arbitrations, debriefs, briefings, null, operatives));
        assertThatNullPointerException().isThrownBy(
                () -> new ArbitrationSubjects(arbitrations, debriefs, briefings, reports, null));
    }

    @Test
    void theOwnersOfTheDebriefedOperativesChallengeTheCommanderOfTheBriefing() {
        UUID briefing = UUID.randomUUID();
        Debrief debrief = Debrief.builder().id(UUID.randomUUID()).briefing(briefing)
                .operativeDebrief(OperativeDebrief.builder().operative(ofClaimant.getId()).build())
                .operativeDebrief(OperativeDebrief.builder().operative(ofNobody.getId()).build()).build();
        when(debriefs.findById(debrief.getId())).thenReturn(Optional.of(debrief));
        when(briefings.findById(briefing)).thenReturn(Optional.of(
                Briefing.builder().id(briefing).commander(RESPONDENT_ID).build()));

        ArbitrationSubjects.Involvement result = subjects.resolve(ArbitrationSubject.debrief(debrief.getId()))
                .orElseThrow();

        assertThat(result.involved()).containsExactly(CLAIMANT_ID);
        assertThat(result.respondents()).containsExactly(RESPONDENT_ID);
        assertThat(result.judgeMissing()).isFalse();
    }

    @Test
    void aDebriefWithoutTeamAndBriefingInvolvesNobody() {
        Debrief debrief = Debrief.builder().id(UUID.randomUUID()).briefing(UUID.randomUUID()).build();
        when(debriefs.findById(debrief.getId())).thenReturn(Optional.of(debrief));
        when(briefings.findById(any())).thenReturn(Optional.empty());

        ArbitrationSubjects.Involvement result = subjects.resolve(ArbitrationSubject.debrief(debrief.getId()))
                .orElseThrow();

        assertThat(result.involved()).isEmpty();
        assertThat(result.respondents()).isEmpty();
        verify(operatives, never()).findByIds(any());
    }

    @Test
    void theOwnersOfConfirmedOperativesChallengeTheCommanderOfTheReport() {
        Report report = Report.builder().id(UUID.randomUUID()).commander(RESPONDENT_ID)
                .member(OperativeReportDebrief.tentative(ofClaimant.getId()).confirmed())
                .member(OperativeReportDebrief.tentative(ofWitness.getId())).build();
        when(reports.findById(report.getId())).thenReturn(Optional.of(report));

        ArbitrationSubjects.Involvement result = subjects.resolve(ArbitrationSubject.report(report.getId()))
                .orElseThrow();

        assertThat(result.involved()).containsExactly(CLAIMANT_ID);
        assertThat(result.respondents()).containsExactly(RESPONDENT_ID);
    }

    @Test
    void deletedAndMissingDebriefsAndReportsAreNoSubject() {
        UUID debrief = UUID.randomUUID();
        UUID report = UUID.randomUUID();
        when(debriefs.findById(debrief)).thenReturn(Optional.of(Debrief.builder().id(debrief).deleted(NOW).build()));
        when(reports.findById(report)).thenReturn(Optional.of(Report.builder().id(report).deleted(NOW).build()));

        assertThat(subjects.resolve(ArbitrationSubject.debrief(debrief))).isEmpty();
        assertThat(subjects.resolve(ArbitrationSubject.report(report))).isEmpty();
        assertThat(subjects.resolve(ArbitrationSubject.debrief(UUID.randomUUID()))).isEmpty();
        assertThat(subjects.resolve(ArbitrationSubject.report(UUID.randomUUID()))).isEmpty();
    }

    @Test
    void thePartiesChallengeTheJudgeOfAnArbitration() {
        Arbitration arbitration = arbitration();
        when(arbitrations.findById(arbitration.getId())).thenReturn(Optional.of(arbitration));

        ArbitrationSubjects.Involvement result = subjects.resolve(ArbitrationSubject.judge(arbitration.getId()))
                .orElseThrow();

        assertThat(result.involved()).containsExactlyInAnyOrder(CLAIMANT_ID, RESPONDENT_ID);
        assertThat(result.respondents()).containsExactly(JUDGE_ID);
        assertThat(result.judgeMissing()).isFalse();
    }

    @Test
    void anArbitrationWithoutJudgeHasNoJudgeToChallenge() {
        Arbitration arbitration = arbitration().toBuilder().judge(null).judgment("SYN judgment").build();
        when(arbitrations.findById(arbitration.getId())).thenReturn(Optional.of(arbitration));

        ArbitrationSubjects.Involvement result = subjects.resolve(ArbitrationSubject.judge(arbitration.getId()))
                .orElseThrow();

        assertThat(result.respondents()).isEmpty();
        assertThat(result.judgeMissing()).isTrue();
    }

    @Test
    void theUsersOfABlocklistEntryChallengeEachOtherAndTheJudgeWhoAddedIt() {
        Arbitration arbitration = arbitration().toBuilder()
                .block(ArbitrationBlock.of(CLAIMANT_ID, RESPONDENT_ID, JUDGE_ID)).build();
        when(arbitrations.findById(arbitration.getId())).thenReturn(Optional.of(arbitration));

        ArbitrationSubjects.Involvement result = subjects.resolve(
                ArbitrationSubject.blocklistEntry(arbitration.getId(), RESPONDENT_ID, CLAIMANT_ID)).orElseThrow();

        assertThat(result.involved()).containsExactlyInAnyOrder(CLAIMANT_ID, RESPONDENT_ID);
        assertThat(result.respondents()).containsExactlyInAnyOrder(CLAIMANT_ID, RESPONDENT_ID, JUDGE_ID);
    }

    @Test
    void aBlocklistEntryWithoutAuthorChallengesOnlyTheUsers() {
        Arbitration arbitration = arbitration().toBuilder()
                .block(ArbitrationBlock.of(CLAIMANT_ID, RESPONDENT_ID, null)).build();
        when(arbitrations.findById(arbitration.getId())).thenReturn(Optional.of(arbitration));

        assertThat(subjects.resolve(ArbitrationSubject.blocklistEntry(arbitration.getId(), CLAIMANT_ID,
                RESPONDENT_ID)).orElseThrow().respondents()).isEqualTo(Set.of(CLAIMANT_ID, RESPONDENT_ID));
    }

    @Test
    void deletedArbitrationsAndUnknownEntriesAreNoSubject() {
        Arbitration deleted = arbitration().toBuilder().deleted(NOW)
                .block(ArbitrationBlock.of(CLAIMANT_ID, RESPONDENT_ID, null)).build();
        Arbitration active = arbitration();
        when(arbitrations.findById(deleted.getId())).thenReturn(Optional.of(deleted));
        when(arbitrations.findById(active.getId())).thenReturn(Optional.of(active));

        assertThat(subjects.resolve(ArbitrationSubject.judge(deleted.getId()))).isEmpty();
        assertThat(subjects.resolve(ArbitrationSubject.blocklistEntry(deleted.getId(), CLAIMANT_ID,
                RESPONDENT_ID))).isEmpty();
        assertThat(subjects.resolve(ArbitrationSubject.blocklistEntry(active.getId(), CLAIMANT_ID,
                RESPONDENT_ID))).isEmpty();
    }
}
