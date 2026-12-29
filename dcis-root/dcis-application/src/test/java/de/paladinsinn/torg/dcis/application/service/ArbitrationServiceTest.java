/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationJudgeConflictException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationSubjectNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidArbitrationException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationCreated;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeAssigned;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeNeeded;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPolicy;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;

import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.ANONYMOUS;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLAIMANT;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLAIMANT_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.ORGA;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.ORGA_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.OTHER_JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.OTHER_JUDGE_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.RESPONDENT;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.RESPONDENT_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.STRANGER;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.TEXTS;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.WITHOUT_PROFILE;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.WITNESS_ID;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.arbitration;
import static de.paladinsinn.torg.dcis.application.service.ArbitrationFixtures.profile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The use cases of the arbitrations (ADR-060): roles, the parties of a new arbitration, the judgment, the manual
 * assignment, the arbitration-blocklist, the history entries (ADR-053), and the domain events.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ArbitrationServiceTest {
    private static final PageRequest PAGE = new PageRequest(0, 20);
    private static final UUID REPORT_ID = UUID.fromString("00000000-0000-4000-8000-0000000000f1");

    @Mock
    private ArbitrationPersistencePort persistence;
    @Mock
    private UserProfilePersistencePort profiles;
    @Mock
    private ArbitrationSubjects subjects;
    @Mock
    private ArbitrationAssignmentService assignment;
    @Mock
    private HistoryPersistencePort historyPersistence;

    private final Map<UUID, Arbitration> store = new HashMap<>();
    private final Map<UUID, UserProfile> profileStore = new HashMap<>();
    private ArbitrationFixtures.RecordingEvents events;
    private ArbitrationService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        events = ArbitrationFixtures.events(historyPersistence);
        service = new ArbitrationService(persistence, profiles, subjects, assignment, new ArbitrationPolicy(),
                events, CLOCK);
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(store.get(call.getArgument(0))));
        when(persistence.save(any())).thenAnswer(call -> {
            Arbitration saved = call.getArgument(0);
            store.put(saved.getId(), saved);
            return saved;
        });
        when(profiles.findById(any())).thenAnswer(call -> Optional.ofNullable(profileStore.get(call.getArgument(0))));
        when(profiles.findAllById(any())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0)).stream()
                .map(profileStore::get).filter(Objects::nonNull).toList());
        for (UUID id : List.of(CLAIMANT_ID, RESPONDENT_ID, WITNESS_ID, ORGA_ID)) {
            profileStore.put(id, profile(id, UserRole.HANDLER));
        }
        profileStore.put(JUDGE_ID, profile(JUDGE_ID, UserRole.JUDGE));
        profileStore.put(OTHER_JUDGE_ID, profile(OTHER_JUDGE_ID, UserRole.JUDGE));
    }

    private Arbitration stored(final Arbitration arbitration) {
        store.put(arbitration.getId(), arbitration);
        return arbitration;
    }

    private HistoryEntry savedEntry() {
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(historyPersistence, org.mockito.Mockito.atLeastOnce()).append(entry.capture());
        return entry.getValue();
    }

    private static Arbitration draft(final ArbitrationSubject subject) {
        return Arbitration.builder().name("SYN Arbitration").claim("SYN claim").subject(subject)
                .party(ArbitrationParty.of(WITNESS_ID, ArbitrationPartyRole.WITNESS)).build();
    }

    private void involvement(final ArbitrationSubject subject, final Set<UUID> involved, final Set<UUID> respondents,
                             final boolean judgeMissing) {
        when(subjects.resolve(subject)).thenReturn(Optional.of(
                new ArbitrationSubjects.Involvement(involved, respondents, judgeMissing)));
    }

    private static List<Violation> violations(final Throwable failure) {
        return ((InvalidArbitrationException) failure).violationCodes();
    }

    @Test
    void theConstructorRejectsMissingCollaborators() {
        ArbitrationPolicy policy = new ArbitrationPolicy();
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationService(
                null, profiles, subjects, assignment, policy, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationService(
                persistence, null, subjects, assignment, policy, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationService(
                persistence, profiles, null, assignment, policy, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationService(
                persistence, profiles, subjects, null, policy, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationService(
                persistence, profiles, subjects, assignment, null, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationService(
                persistence, profiles, subjects, assignment, policy, null, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationService(
                persistence, profiles, subjects, assignment, policy, events, null));
    }

    // ---- reading ----

    @Test
    void judgesAdminsPartiesAndTheStarterReadAnArbitration() {
        Arbitration arbitration = stored(arbitration().toBuilder().startedBy(ORGA_ID).build());

        assertThat(service.findById(arbitration.getId(), false, JUDGE)).contains(arbitration);
        assertThat(service.findById(arbitration.getId(), false, OTHER_JUDGE)).contains(arbitration);
        assertThat(service.findById(arbitration.getId(), false, ADMIN)).contains(arbitration);
        assertThat(service.findById(arbitration.getId(), false, CLAIMANT)).contains(arbitration);
        assertThat(service.findById(arbitration.getId(), false, ORGA)).contains(arbitration);
        assertThat(service.findById(arbitration.getId(), false, STRANGER)).isEmpty();
        assertThat(service.findById(arbitration.getId(), false, ANONYMOUS)).isEmpty();
        assertThat(service.findById(UUID.randomUUID(), false, JUDGE)).isEmpty();
    }

    @Test
    void deletedArbitrationsAreReadOnlyOnRequestOfTheManagers() {
        Arbitration deleted = stored(arbitration().toBuilder().deleted(NOW).build());

        assertThat(service.findById(deleted.getId(), false, JUDGE)).isEmpty();
        assertThat(service.findById(deleted.getId(), true, JUDGE)).contains(deleted);
        assertThatThrownBy(() -> service.findById(deleted.getId(), true, CLAIMANT))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void managersSearchEveryArbitrationAndOthersTheirOwn() {
        Page<Arbitration> page = new Page<>(List.of(arbitration()), 0, 20, 1);
        when(persistence.search(any(), any(), any())).thenReturn(page);

        assertThat(service.search(ArbitrationFilter.active(), PAGE, JUDGE)).isSameAs(page);
        verify(persistence).search(ArbitrationFilter.active(), null, PAGE);
        assertThat(service.search(new ArbitrationFilter(true, false), PAGE, CLAIMANT)).isSameAs(page);
        verify(persistence).search(new ArbitrationFilter(true, false), CLAIMANT_ID, PAGE);
        service.search(new ArbitrationFilter(false, true), PAGE, ADMIN);
        verify(persistence).search(new ArbitrationFilter(false, true), null, PAGE);
    }

    @Test
    void anonymousCallersAndDeletedEntriesForOthersAreDenied() {
        assertThatThrownBy(() -> service.search(ArbitrationFilter.active(), PAGE, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.search(new ArbitrationFilter(false, true), PAGE, CLAIMANT))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).search(any(), any(), any());
    }

    @Test
    void involvedUsersAndOrgasMayStartAnArbitration() {
        ArbitrationSubject report = ArbitrationSubject.report(REPORT_ID);
        involvement(report, Set.of(CLAIMANT_ID), Set.of(RESPONDENT_ID), false);
        ArbitrationSubject judge = ArbitrationSubject.judge(UUID.randomUUID());
        involvement(judge, Set.of(CLAIMANT_ID), Set.of(), true);

        assertThat(service.mayStart(report, CLAIMANT)).isTrue();
        assertThat(service.mayStart(report, ORGA)).isTrue();
        assertThat(service.mayStart(report, STRANGER)).isFalse();
        assertThat(service.mayStart(judge, CLAIMANT)).isFalse();
        assertThat(service.mayStart(ArbitrationSubject.debrief(UUID.randomUUID()), ORGA)).isFalse();
        assertThat(service.mayStart(report, ANONYMOUS)).isFalse();
        assertThat(service.mayStart(report, WITHOUT_PROFILE)).isFalse();
        assertThat(service.mayStart(null, ORGA)).isFalse();
        assertThat(service.mayStart(ArbitrationSubject.report(null), ORGA)).isFalse();
    }

    // ---- creating ----

    @Test
    void anInvolvedUserIsTheClaimantAndTheChallengedUserTheRespondent() {
        ArbitrationSubject subject = ArbitrationSubject.report(REPORT_ID);
        involvement(subject, Set.of(CLAIMANT_ID, WITNESS_ID), Set.of(RESPONDENT_ID, CLAIMANT_ID), false);

        Arbitration result = service.create(draft(subject), null, CLAIMANT);

        assertThat(result.getParties()).extracting(ArbitrationParty::getProfile, ArbitrationParty::getRole)
                .containsExactly(tuple(CLAIMANT_ID, ArbitrationPartyRole.CLAIMANT),
                        tuple(RESPONDENT_ID, ArbitrationPartyRole.RESPONDENT));
        assertThat(result.getStartedBy()).isEqualTo(CLAIMANT_ID);
        assertThat(result.getVersion()).isNull();
        HistoryEntry entry = savedEntry();
        assertThat(entry.getData()).isEqualTo("Created arbitration");
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.ARBITRATION);
        assertThat(entry.getCreator()).isEqualTo(CLAIMANT_ID);
        assertThat(events.published).containsExactly(new ArbitrationJudgeNeeded(result.getId(), null),
                new ArbitrationCreated(result.getId()));
    }

    @Test
    void anOrgaStartsAnArbitrationForTheInvolvedUsers() {
        ArbitrationSubject subject = ArbitrationSubject.blocklistEntry(UUID.randomUUID(), CLAIMANT_ID,
                RESPONDENT_ID);
        involvement(subject, Set.of(CLAIMANT_ID, WITNESS_ID, RESPONDENT_ID), Set.of(RESPONDENT_ID, JUDGE_ID),
                false);

        Arbitration result = service.create(draft(subject), "SYN started by the orga", ORGA);

        assertThat(result.getParties()).extracting(ArbitrationParty::getProfile, ArbitrationParty::getRole)
                .containsExactlyInAnyOrder(tuple(CLAIMANT_ID, ArbitrationPartyRole.OTHER),
                        tuple(WITNESS_ID, ArbitrationPartyRole.OTHER),
                        tuple(RESPONDENT_ID, ArbitrationPartyRole.RESPONDENT),
                        tuple(JUDGE_ID, ArbitrationPartyRole.RESPONDENT));
        assertThat(result.getStartedBy()).isEqualTo(ORGA_ID);
        assertThat(savedEntry().getData()).isEqualTo("SYN started by the orga");
    }

    @Test
    void theCreatedArbitrationIsReadAgainAfterTheAssignment() {
        ArbitrationSubject subject = ArbitrationSubject.report(REPORT_ID);
        involvement(subject, Set.of(CLAIMANT_ID), Set.of(RESPONDENT_ID), false);
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(store.get(call.getArgument(0)))
                .map(found -> found.withJudge(JUDGE_ID, CLOCK)));

        assertThat(service.create(draft(subject), null, CLAIMANT).getJudge()).isEqualTo(JUDGE_ID);

        when(persistence.findById(any())).thenReturn(Optional.empty());
        assertThat(service.create(draft(subject), null, CLAIMANT).getJudge()).isNull();
    }

    @Test
    void onlyInvolvedUsersAndOrgasWithAProfileStartArbitrations() {
        ArbitrationSubject subject = ArbitrationSubject.report(REPORT_ID);
        involvement(subject, Set.of(CLAIMANT_ID), Set.of(RESPONDENT_ID), false);

        // Not involved and no orga: the answer of a missing subject, so it reveals nothing.
        assertThatThrownBy(() -> service.create(draft(subject), null, STRANGER))
                .isInstanceOf(ArbitrationSubjectNotFoundException.class);
        ArbitrationSubject judge = ArbitrationSubject.judge(UUID.randomUUID());
        involvement(judge, Set.of(CLAIMANT_ID), Set.of(JUDGE_ID), false);
        assertThatThrownBy(() -> service.create(draft(judge), null, STRANGER))
                .isInstanceOf(ArbitrationSubjectNotFoundException.class);
        assertThatThrownBy(() -> service.create(draft(subject), null, ANONYMOUS))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.create(draft(subject), null, WITHOUT_PROFILE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
        assertThat(events.published).isEmpty();
    }

    @Test
    void anUnknownSubjectAnswersNotFound() {
        ArbitrationSubject subject = ArbitrationSubject.debrief(UUID.randomUUID());
        when(subjects.resolve(subject)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(draft(subject), null, ORGA))
                .isInstanceOf(ArbitrationSubjectNotFoundException.class)
                .hasMessageContaining(ArbitrationSubjectType.DEBRIEF.name());
    }

    @Test
    void anIncompleteSubjectInvalidDataAndAMissingJudgeAreRejected() {
        assertThatThrownBy(() -> service.create(draft(null), null, ORGA))
                .satisfies(failure -> assertThat(violations(failure))
                        .containsExactly(Violation.of("subject", Violation.REQUIRED)));
        assertThatThrownBy(() -> service.create(draft(ArbitrationSubject.report(null)), null, ORGA))
                .isInstanceOf(InvalidArbitrationException.class);

        ArbitrationSubject judge = ArbitrationSubject.judge(UUID.randomUUID());
        involvement(judge, Set.of(CLAIMANT_ID), Set.of(), true);
        assertThatThrownBy(() -> service.create(draft(judge), null, CLAIMANT))
                .satisfies(failure -> assertThat(violations(failure))
                        .containsExactly(Violation.of("subject", ArbitrationPolicy.NO_JUDGE)));

        ArbitrationSubject report = ArbitrationSubject.report(REPORT_ID);
        involvement(report, Set.of(CLAIMANT_ID), Set.of(RESPONDENT_ID), false);
        assertThatThrownBy(() -> service.create(draft(report).toBuilder().name(" ").build(),
                ServiceFixtures.tooLongEntry(), CLAIMANT))
                .satisfies(failure -> assertThat(violations(failure)).containsExactly(
                        Violation.of("name", Violation.REQUIRED),
                        Violation.of("historyEntry", Violation.LENGTH, 1, HistoryEntry.MAX_DATA_LENGTH)));
        verify(persistence, never()).save(any());
    }

    // ---- editing ----

    @Test
    void thePrecedingJudgeChangesNameClaimAndParties() {
        Arbitration arbitration = stored(arbitration());
        Arbitration changes = arbitration.toBuilder().name("SYN Renamed")
                .party(ArbitrationParty.of(WITNESS_ID, ArbitrationPartyRole.WITNESS)).build();

        Arbitration result = service.update(arbitration.getId(), changes, null, null, JUDGE);

        assertThat(result.getName()).isEqualTo("SYN Renamed");
        assertThat(result.partyIds()).containsExactly(CLAIMANT_ID, RESPONDENT_ID, WITNESS_ID);
        assertThat(savedEntry().getData()).isEqualTo("Modified arbitration");
        assertThat(service.update(arbitration.getId(), changes.toBuilder().version(null).build(), null, null, ADMIN)
                .getName()).isEqualTo("SYN Renamed");
    }

    @Test
    void aJudgeWhoBecomesBarredByNewPartiesIsReleased() {
        Arbitration arbitration = stored(arbitration());
        Arbitration changes = arbitration.toBuilder()
                .party(ArbitrationParty.of(WITNESS_ID, ArbitrationPartyRole.WITNESS)).build();
        when(assignment.isBarred(any(), eq(JUDGE_ID))).thenReturn(true);

        Arbitration result = service.update(arbitration.getId(), changes, null, null, ADMIN);

        assertThat(result.getJudge()).isNull();
        assertThat(savedEntry().getData()).isEqualTo(
                "Removed preceding judge " + JUDGE_ID + " because of a conflict of interest");
        assertThat(events.published).containsExactly(new ArbitrationJudgeNeeded(arbitration.getId(), JUDGE_ID));
    }

    @Test
    void theBarIsCheckedOnlyForChangedPartiesAndAPresidingJudge() {
        Arbitration arbitration = stored(arbitration());
        Arbitration withoutJudge = stored(arbitration().toBuilder().judge(null).build());
        when(assignment.isBarred(any(), any())).thenReturn(true);

        service.update(arbitration.getId(), arbitration.toBuilder().name("SYN Renamed").build(), null, null, JUDGE);
        service.update(withoutJudge.getId(), withoutJudge.toBuilder()
                .party(ArbitrationParty.of(WITNESS_ID, ArbitrationPartyRole.WITNESS)).build(), null, null, ADMIN);

        verify(assignment, never()).isBarred(any(), any());
        assertThat(events.published).isEmpty();
    }

    @Test
    void aReleasedJudgeLeavesTheArbitrationWithoutJudgeIfItCannotBeReadAgain() {
        Arbitration arbitration = arbitration();
        when(persistence.findById(arbitration.getId())).thenReturn(Optional.of(arbitration), Optional.empty());
        when(assignment.isBarred(any(), eq(JUDGE_ID))).thenReturn(true);

        Arbitration result = service.update(arbitration.getId(), arbitration.toBuilder()
                .party(ArbitrationParty.of(WITNESS_ID, ArbitrationPartyRole.WITNESS)).build(), null, null, ADMIN);

        assertThat(result.getJudge()).isNull();
        assertThat(result.partyIds()).contains(WITNESS_ID);
    }

    @Test
    void aDeactivatedJudgeActsNoMore() {
        Arbitration arbitration = stored(arbitration());
        profileStore.put(JUDGE_ID, profileStore.get(JUDGE_ID).toBuilder().deleted(NOW).build());
        OperativeCaller judgeWithoutProfile = new OperativeCaller("syn-judge-x", Set.of("JUDGE"));

        assertThatThrownBy(() -> service.update(arbitration.getId(), arbitration, null, null, JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.conclude(arbitration.getId(), "SYN", shown(arbitration), null, JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.addBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID, JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.addBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID,
                judgeWithoutProfile)).isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void unknownPartiesAndInvalidDataAreRejected() {
        Arbitration arbitration = stored(arbitration());
        UUID unknown = UUID.fromString("00000000-0000-4000-8000-00000000dead");
        Arbitration changes = arbitration.toBuilder().claim(null)
                .party(ArbitrationParty.of(unknown, ArbitrationPartyRole.EXPERT))
                .party(ArbitrationParty.of(null, ArbitrationPartyRole.OTHER)).build();

        assertThatThrownBy(() -> service.update(arbitration.getId(), changes, null, null, JUDGE))
                .satisfies(failure -> assertThat(violations(failure)).containsExactly(
                        Violation.of("claim", Violation.REQUIRED),
                        Violation.of("parties", Violation.REQUIRED),
                        Violation.of("parties", UserProfilePolicy.UNKNOWN_USER, unknown)));
        assertThatThrownBy(() -> service.update(arbitration.getId(), arbitration, null, ServiceFixtures.tooLongEntry(),
                JUDGE)).isInstanceOf(InvalidArbitrationException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void otherJudgesPartiesAndStrangersDoNotEdit() {
        Arbitration arbitration = stored(arbitration());

        assertThatThrownBy(() -> service.update(arbitration.getId(), arbitration, null, null, OTHER_JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(arbitration.getId(), arbitration, null, null, CLAIMANT))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.update(arbitration.getId(), arbitration, null, null, STRANGER))
                .isInstanceOf(ArbitrationNotFoundException.class);
        // A former judge without the role JUDGE reads the arbitration no more, so it answers like a missing one.
        OperativeCaller formerJudge = new OperativeCaller("syn-former-judge", Set.of("HANDLER"), JUDGE_ID);
        assertThatThrownBy(() -> service.update(arbitration.getId(), arbitration, null, null, formerJudge))
                .isInstanceOf(ArbitrationNotFoundException.class);
    }

    /** The version of the change has no effect: the last save wins (ADR-060). */
    @Test
    void theLastSaveWins() {
        Arbitration arbitration = stored(arbitration());

        assertThat(service.update(arbitration.getId(), arbitration.toBuilder().version(1).name("SYN Later").build(),
                null, null, JUDGE).getName()).isEqualTo("SYN Later");
    }

    @Test
    void aFormDoesNotBringBackAPartyThatSomebodyElseRemoved() {
        Arbitration arbitration = stored(arbitration());
        // The form showed the claimant, the respondent, and a witness who is no party any more; it adds nobody,
        // removes the respondent, and does not know the party that somebody else added.
        UUID added = ORGA_ID;
        Arbitration present = stored(arbitration.toBuilder()
                .party(ArbitrationParty.of(added, ArbitrationPartyRole.OTHER)).build());
        Arbitration changes = arbitration.toBuilder().clearParties()
                .party(ArbitrationParty.of(CLAIMANT_ID, ArbitrationPartyRole.OTHER))
                .party(ArbitrationParty.of(WITNESS_ID, ArbitrationPartyRole.WITNESS)).build();

        Arbitration result = service.update(present.getId(), changes, new ArbitrationShown(null,
                Set.of(CLAIMANT_ID, RESPONDENT_ID, WITNESS_ID), null), null, ADMIN);

        assertThat(result.partyIds()).containsExactlyInAnyOrder(CLAIMANT_ID, added);
        assertThat(result.getParties()).filteredOn(party -> party.getProfile().equals(CLAIMANT_ID)).singleElement()
                .extracting(ArbitrationParty::getRole).isEqualTo(ArbitrationPartyRole.OTHER);
    }

    @Test
    void nobodyChangesAnArbitrationThatWasConcludedUnseen() {
        Arbitration open = arbitration();
        Arbitration concluded = stored(open.conclude("SYN judgment", CLOCK));

        assertThatThrownBy(() -> service.update(concluded.getId(), concluded, shown(open), null, JUDGE))
                .isInstanceOfSatisfying(ConcurrentChangeException.class, conflict -> {
                    assertThat(conflict.getType()).isEqualTo(HistoryOwnerType.ARBITRATION);
                    assertThat(conflict.getId()).isEqualTo(concluded.getId());
                });
        assertThat(service.update(concluded.getId(), concluded, shown(concluded), null, JUDGE)).isNotNull();
    }

    /** A judgment decides exactly what the page showed, so a double submit records it once (ADR-060). */
    @Test
    void aJudgmentAboutAnUnseenStateIsRefused() {
        Arbitration arbitration = stored(arbitration().toBuilder().claim("SYN line\nSYN next").build());
        Set<UUID> parties = arbitration.partyIds();

        for (ArbitrationShown unseen : List.of(new ArbitrationShown("SYN other", parties, null),
                new ArbitrationShown(arbitration.getClaim(), Set.of(CLAIMANT_ID), null),
                new ArbitrationShown(arbitration.getClaim(), parties, "SYN judgment"), ArbitrationShown.NOTHING)) {
            assertThatThrownBy(() -> service.conclude(arbitration.getId(), "SYN", unseen, null, JUDGE))
                    .isInstanceOf(ConcurrentChangeException.class);
        }
        ArbitrationShown form = new ArbitrationShown("SYN line\r\nSYN next", parties, "");
        stored(service.conclude(arbitration.getId(), "SYN", form, null, JUDGE));
        assertThatThrownBy(() -> service.conclude(arbitration.getId(), "SYN", form, null, JUDGE))
                .isInstanceOf(ConcurrentChangeException.class);
    }

    @Test
    void missingAndDeletedArbitrationsAreNotEdited() {
        Arbitration deleted = stored(arbitration().toBuilder().deleted(NOW).build());

        assertThatThrownBy(() -> service.update(deleted.getId(), deleted, null, null, ADMIN))
                .isInstanceOf(ArbitrationNotFoundException.class);
        assertThatThrownBy(() -> service.update(UUID.randomUUID(), deleted, null, null, ADMIN))
                .isInstanceOf(ArbitrationNotFoundException.class);
    }

    // ---- concluding ----

    @Test
    void theJudgmentConcludesTheArbitrationOnce() {
        Arbitration arbitration = stored(arbitration());

        Arbitration result = service.conclude(arbitration.getId(), "  SYN judgment ", shown(arbitration), null, JUDGE);

        assertThat(result.isConcluded()).isTrue();
        assertThat(result.getJudgment()).isEqualTo("SYN judgment");
        assertThat(savedEntry().getData()).isEqualTo("Concluded arbitration");
        assertThat(events.published).isEmpty();

        Arbitration replaced = service.conclude(arbitration.getId(), "SYN corrected", shown(result), null, ADMIN);

        assertThat(replaced.getJudgment()).isEqualTo("SYN corrected");
        assertThat(savedEntry().getData()).isEqualTo("Modified arbitration");
        assertThat(events.published).isEmpty();
    }

    @Test
    void aJudgmentIsMandatoryAndLimited() {
        Arbitration arbitration = stored(arbitration());

        assertThatThrownBy(() -> service.conclude(arbitration.getId(), null, shown(arbitration), null, JUDGE))
                .satisfies(failure -> assertThat(violations(failure))
                        .containsExactly(Violation.of("judgment", Violation.REQUIRED)));
        assertThatThrownBy(() -> service.conclude(arbitration.getId(), " ", shown(arbitration), null, JUDGE))
                .satisfies(failure -> assertThat(violations(failure))
                        .containsExactly(Violation.of("judgment", Violation.REQUIRED)));
        assertThatThrownBy(() -> service.conclude(arbitration.getId(), "SYN", shown(arbitration), ServiceFixtures.tooLongEntry(),
                JUDGE)).isInstanceOf(InvalidArbitrationException.class);
        assertThatThrownBy(() -> service.conclude(arbitration.getId(), "SYN", ArbitrationShown.NOTHING, null, JUDGE))
                .isInstanceOf(ConcurrentChangeException.class);
        assertThatThrownBy(() -> service.conclude(arbitration.getId(), "SYN", shown(arbitration), null, CLAIMANT))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThat(events.published).isEmpty();
    }

    // ---- deleting and restoring ----

    @Test
    void onlyAdminsDelete() {
        Arbitration arbitration = stored(arbitration());

        assertThatThrownBy(() -> service.delete(arbitration.getId(), JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        service.delete(arbitration.getId(), STRANGER);
        verify(persistence, never()).save(any());

        service.delete(arbitration.getId(), ADMIN);

        assertThat(store.get(arbitration.getId()).isDeleted()).isTrue();
        assertThat(savedEntry().getData()).isEqualTo("Deleted arbitration");
    }

    @Test
    void deletingAMissingOrDeletedArbitrationChangesNothing() {
        Arbitration deleted = stored(arbitration().toBuilder().deleted(NOW).build());

        service.delete(UUID.randomUUID(), ADMIN);
        service.delete(deleted.getId(), ADMIN);

        verify(persistence, never()).save(any());
    }

    @Test
    void thePrecedingJudgeRestoresAnArbitration() {
        Arbitration deleted = stored(arbitration().toBuilder().deleted(NOW).build());

        Arbitration result = service.restore(deleted.getId(), JUDGE);

        assertThat(result.isDeleted()).isFalse();
        assertThat(savedEntry().getData()).isEqualTo("Restored arbitration");
        assertThat(events.published).isEmpty();
        assertThat(service.restore(deleted.getId(), JUDGE)).isSameAs(store.get(deleted.getId()));
    }

    @Test
    void aRestoredArbitrationWithoutAnEligibleJudgeAsksForOne() {
        Arbitration formerJudge = stored(arbitration().toBuilder().judge(WITNESS_ID).deleted(NOW).build());
        Arbitration noJudge = stored(arbitration().toBuilder().judge(null).deleted(NOW).build());
        Arbitration deactivatedJudge = stored(arbitration().toBuilder().judge(OTHER_JUDGE_ID).deleted(NOW).build());
        profileStore.put(OTHER_JUDGE_ID, profileStore.get(OTHER_JUDGE_ID).toBuilder().deleted(NOW).build());
        Arbitration concluded = stored(arbitration().toBuilder().judge(null).judgment("SYN").deleted(NOW).build());

        service.restore(formerJudge.getId(), ADMIN);
        service.restore(noJudge.getId(), ADMIN);
        service.restore(deactivatedJudge.getId(), ADMIN);
        service.restore(concluded.getId(), ADMIN);

        assertThat(events.published).containsExactly(new ArbitrationJudgeNeeded(formerJudge.getId(), WITNESS_ID),
                new ArbitrationJudgeNeeded(noJudge.getId(), null),
                new ArbitrationJudgeNeeded(deactivatedJudge.getId(), OTHER_JUDGE_ID));
    }

    @Test
    void aRestoredArbitrationWithABarredJudgeReleasesIt() {
        Arbitration deleted = stored(arbitration().toBuilder().deleted(NOW).build());
        when(assignment.isBarred(any(), eq(JUDGE_ID))).thenReturn(true);

        Arbitration result = service.restore(deleted.getId(), ADMIN);

        assertThat(result.getJudge()).isNull();
        assertThat(result.isDeleted()).isFalse();
        assertThat(savedEntry().getData()).isEqualTo(
                "Removed preceding judge " + JUDGE_ID + " because of a conflict of interest");
        assertThat(events.published).containsExactly(new ArbitrationJudgeNeeded(deleted.getId(), JUDGE_ID));
    }

    @Test
    void theRestoredArbitrationIsReadAgainAfterTheAssignment() {
        Arbitration noJudge = stored(arbitration().toBuilder().judge(null).deleted(NOW).build());
        when(persistence.findById(noJudge.getId())).thenReturn(Optional.of(noJudge), Optional.empty());

        assertThat(service.restore(noJudge.getId(), ADMIN).isDeleted()).isFalse();
    }

    @Test
    void othersDoNotRestore() {
        Arbitration deleted = stored(arbitration().toBuilder().deleted(NOW).build());

        assertThatThrownBy(() -> service.restore(deleted.getId(), OTHER_JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.restore(deleted.getId(), STRANGER))
                .isInstanceOf(ArbitrationNotFoundException.class);
        assertThatThrownBy(() -> service.restore(UUID.randomUUID(), ADMIN))
                .isInstanceOf(ArbitrationNotFoundException.class);
    }

    // ---- manual assignment ----

    @Test
    void anAdminAssignsAJudgeByHand() {
        Arbitration arbitration = stored(arbitration().toBuilder().judge(null).build());

        Arbitration result = service.assignJudge(arbitration.getId(), OTHER_JUDGE_ID, arbitration.getJudge(), ADMIN);

        assertThat(result.getJudge()).isEqualTo(OTHER_JUDGE_ID);
        assertThat(result.getJudgeAssignedAt()).isEqualTo(NOW);
        HistoryEntry entry = savedEntry();
        assertThat(entry.getData()).isEqualTo("Assigned preceding judge " + OTHER_JUDGE_ID);
        assertThat(entry.getCreator()).isEqualTo(ArbitrationFixtures.ADMIN_ID);
        assertThat(events.published).containsExactly(
                new ArbitrationJudgeAssigned(arbitration.getId(), OTHER_JUDGE_ID, false));
    }

    @Test
    void assigningThePrecedingJudgeAgainChangesNothing() {
        Arbitration arbitration = stored(arbitration());

        assertThat(service.assignJudge(arbitration.getId(), JUDGE_ID, JUDGE_ID, ADMIN)).isSameAs(arbitration);
        verify(persistence, never()).save(any());
    }

    @Test
    void aBarredJudgeIsAConflictWithoutDetails() {
        Arbitration arbitration = stored(arbitration());
        when(assignment.isBarred(arbitration, OTHER_JUDGE_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.assignJudge(arbitration.getId(), OTHER_JUDGE_ID,
                arbitration.getJudge(), ADMIN))
                .isInstanceOf(ArbitrationJudgeConflictException.class)
                .hasMessageNotContaining(OTHER_JUDGE_ID.toString());
        verify(assignment).isBarred(eq(arbitration), eq(OTHER_JUDGE_ID));
    }

    @Test
    void theManualAssignmentNeedsAnAdminAnActiveArbitrationAndAJudge() {
        Arbitration arbitration = stored(arbitration());
        Arbitration concluded = stored(arbitration().toBuilder().judgment("SYN").build());

        assertThatThrownBy(() -> service.assignJudge(arbitration.getId(), OTHER_JUDGE_ID, null, JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.assignJudge(arbitration.getId(), OTHER_JUDGE_ID, UUID.randomUUID(), ADMIN))
                .isInstanceOf(ConcurrentChangeException.class);
        assertThatThrownBy(() -> service.assignJudge(concluded.getId(), OTHER_JUDGE_ID,
                concluded.getJudge(), ADMIN))
                .satisfies(failure -> assertThat(violations(failure))
                        .containsExactly(Violation.of("judge", ArbitrationPolicy.CONCLUDED)));
        assertThatThrownBy(() -> service.assignJudge(arbitration.getId(), WITNESS_ID,
                arbitration.getJudge(), ADMIN))
                .satisfies(failure -> assertThat(violations(failure))
                        .containsExactly(Violation.of("judge", ArbitrationPolicy.NOT_A_JUDGE)));
        assertThatThrownBy(() -> service.assignJudge(arbitration.getId(), null,
                arbitration.getJudge(), ADMIN))
                .isInstanceOf(InvalidArbitrationException.class);
        assertThatThrownBy(() -> service.assignJudge(arbitration.getId(), UUID.randomUUID(),
                arbitration.getJudge(), ADMIN))
                .isInstanceOf(InvalidArbitrationException.class);
        assertThatThrownBy(() -> service.assignJudge(UUID.randomUUID(), OTHER_JUDGE_ID, null, ADMIN))
                .isInstanceOf(ArbitrationNotFoundException.class);
    }

    // ---- arbitration-blocklist ----

    @Test
    void everyJudgeAddsAndRemovesAPairOfParties() {
        Arbitration arbitration = stored(arbitration());

        Arbitration added = service.addBlock(arbitration.getId(), RESPONDENT_ID, CLAIMANT_ID, OTHER_JUDGE);

        assertThat(added.block(CLAIMANT_ID, RESPONDENT_ID)).contains(
                ArbitrationBlock.of(CLAIMANT_ID, RESPONDENT_ID, OTHER_JUDGE_ID));
        assertThat(added.block(CLAIMANT_ID, RESPONDENT_ID).orElseThrow().addedBy()).isEqualTo(OTHER_JUDGE_ID);
        assertThat(savedEntry().getData()).isEqualTo(
                "Added user pair " + CLAIMANT_ID + " and " + RESPONDENT_ID + " to the blocklist");
        assertThat(added.getJudge()).isEqualTo(JUDGE_ID);
        assertThat(service.addBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID, ADMIN)).isSameAs(added);

        Arbitration removed = service.removeBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID, ADMIN);

        assertThat(removed.getBlocklist()).isEmpty();
        assertThat(savedEntry().getData()).isEqualTo(
                "Removed user pair " + CLAIMANT_ID + " and " + RESPONDENT_ID + " from the blocklist");
        assertThat(service.removeBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID, JUDGE)).isSameAs(removed);
    }

    @Test
    void aBlockNamesTwoDifferentParties() {
        Arbitration arbitration = stored(arbitration());

        assertThatThrownBy(() -> service.addBlock(arbitration.getId(), CLAIMANT_ID, CLAIMANT_ID, JUDGE))
                .satisfies(failure -> assertThat(violations(failure))
                        .containsExactly(Violation.of("blocklist", ArbitrationPolicy.BLOCK_SELF)));
        assertThatThrownBy(() -> service.addBlock(arbitration.getId(), CLAIMANT_ID, WITNESS_ID, JUDGE))
                .isInstanceOf(InvalidArbitrationException.class);
        verify(persistence, never()).save(any());
    }

    @Test
    void theBlocklistNeedsAnArbitrationAndAJudgeOrAdmin() {
        Arbitration arbitration = stored(arbitration());
        Arbitration deleted = stored(arbitration().toBuilder().deleted(NOW).build());

        assertThatThrownBy(() -> service.addBlock(null, CLAIMANT_ID, RESPONDENT_ID, JUDGE))
                .satisfies(failure -> assertThat(violations(failure))
                        .containsExactly(Violation.of("arbitration", Violation.REQUIRED)));
        assertThatThrownBy(() -> service.removeBlock(null, CLAIMANT_ID, RESPONDENT_ID, JUDGE))
                .isInstanceOf(InvalidArbitrationException.class);
        assertThatThrownBy(() -> service.addBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID, CLAIMANT))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.removeBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID, ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.addBlock(deleted.getId(), CLAIMANT_ID, RESPONDENT_ID, JUDGE))
                .isInstanceOf(ArbitrationNotFoundException.class);
        assertThatThrownBy(() -> service.removeBlock(UUID.randomUUID(), CLAIMANT_ID, RESPONDENT_ID, ADMIN))
                .isInstanceOf(ArbitrationNotFoundException.class);
        assertThatThrownBy(() -> service.addBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID, RESPONDENT))
                .isInstanceOf(OperativeAccessDeniedException.class);
    }

    @Test
    void aJudgeWhoIsAPartyDoesNotChangeTheBlocklistButAnAdminDoes() {
        Arbitration arbitration = stored(arbitration().toBuilder()
                .party(ArbitrationParty.of(OTHER_JUDGE_ID, ArbitrationPartyRole.WITNESS))
                .party(ArbitrationParty.of(ArbitrationFixtures.ADMIN_ID, ArbitrationPartyRole.WITNESS)).build());

        assertThatThrownBy(() -> service.addBlock(arbitration.getId(), OTHER_JUDGE_ID, CLAIMANT_ID, OTHER_JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.removeBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID, OTHER_JUDGE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThat(service.addBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID, ADMIN).getBlocklist())
                .hasSize(1);
    }

    // ---- domain events (ADR-053, ADR-060): no use case skips its event ----

    @Test
    void creatingPublishesTheHistoryEventFirstAndThenTheEventsOfTheDomain() {
        ArbitrationSubject subject = ArbitrationSubject.report(REPORT_ID);
        involvement(subject, Set.of(CLAIMANT_ID), Set.of(RESPONDENT_ID), false);

        Arbitration result = service.create(draft(subject), " SYN text ", CLAIMANT);

        ArbitrationEvent event = EventAsserts.assertEvent(events.single(ArbitrationEvent.class), DcisChange.CREATED,
                CLAIMANT_ID, " SYN text ", HistoryEntries.change(HistoryOwner.of(result), HistoryAction.CREATED));
        assertThat(event.arbitration()).isEqualTo(result);
        assertThat(events.all).extracting(published -> published.getClass().getSimpleName()).containsExactly(
                "ArbitrationEvent", "ArbitrationJudgeNeeded", "ArbitrationCreated");
        assertThat(savedEntry().getData()).isEqualTo("SYN text");
    }

    @Test
    void updatingPublishesAnUpdatedEvent() {
        Arbitration arbitration = stored(arbitration());

        Arbitration result = service.update(arbitration.getId(),
                arbitration.toBuilder().name("SYN Renamed").build(), null, null, JUDGE);

        ArbitrationEvent event = EventAsserts.assertEvent(events.single(ArbitrationEvent.class), DcisChange.UPDATED,
                JUDGE_ID, null, HistoryEntries.change(HistoryOwner.of(result), HistoryAction.MODIFIED));
        assertThat(event.arbitration()).isEqualTo(result);
        assertThat(event.arbitration().getName()).isEqualTo("SYN Renamed");
    }

    @Test
    void releasingABarredJudgeByAnUpdateBecomesASecondEventOfTheSameTransaction() {
        Arbitration arbitration = stored(arbitration());
        when(assignment.isBarred(any(), eq(JUDGE_ID))).thenReturn(true);

        service.update(arbitration.getId(), arbitration.toBuilder()
                .party(ArbitrationParty.of(WITNESS_ID, ArbitrationPartyRole.WITNESS)).build(), null, null, ADMIN);

        assertThat(events.history(ArbitrationEvent.class)).hasSize(2);
        EventAsserts.assertEvent(events.history(ArbitrationEvent.class).get(0), DcisChange.UPDATED,
                ArbitrationFixtures.ADMIN_ID, null,
                HistoryEntries.change(HistoryOwner.of(arbitration), HistoryAction.MODIFIED));
        ArbitrationEvent released = EventAsserts.assertEvent(events.history(ArbitrationEvent.class).get(1),
                DcisChange.UPDATED, ArbitrationFixtures.ADMIN_ID, null,
                HistoryEntries.action(HistoryOwner.of(arbitration), HistoryAction.JUDGE_BARRED, JUDGE_ID));
        assertThat(released.arbitration().getJudge()).isNull();
    }

    @Test
    void theFirstJudgmentPublishesAConcludedEventAndALaterOneAnUpdatedEvent() {
        Arbitration arbitration = stored(arbitration());

        Arbitration first = service.conclude(arbitration.getId(), "SYN judgment", shown(arbitration), " SYN text ", JUDGE);
        Arbitration second = service.conclude(arbitration.getId(), "SYN corrected", shown(first), null, ADMIN);

        assertThat(events.history(ArbitrationEvent.class)).hasSize(2);
        ArbitrationEvent concluded = EventAsserts.assertEvent(events.history(ArbitrationEvent.class).get(0),
                DcisChange.CONCLUDED, JUDGE_ID, " SYN text ",
                HistoryEntries.change(HistoryOwner.of(first), HistoryAction.CONCLUDED));
        assertThat(concluded.arbitration().isConcluded()).isTrue();
        assertThat(concluded.arbitration().getJudgment()).isEqualTo("SYN judgment");
        ArbitrationEvent corrected = EventAsserts.assertEvent(events.history(ArbitrationEvent.class).get(1),
                DcisChange.UPDATED, ArbitrationFixtures.ADMIN_ID, null,
                HistoryEntries.change(HistoryOwner.of(second), HistoryAction.MODIFIED));
        assertThat(corrected.arbitration().getJudgment()).isEqualTo("SYN corrected");
    }

    @Test
    void deletingPublishesADeletedEventAndRestoringAnUpdatedEvent() {
        Arbitration arbitration = stored(arbitration());

        service.delete(arbitration.getId(), ADMIN);

        ArbitrationEvent deleted = EventAsserts.assertEvent(events.single(ArbitrationEvent.class),
                DcisChange.DELETED, ArbitrationFixtures.ADMIN_ID, null,
                HistoryEntries.change(HistoryOwner.of(arbitration), HistoryAction.DELETED));
        assertThat(deleted.arbitration().isDeleted()).isTrue();

        service.restore(arbitration.getId(), JUDGE);

        assertThat(events.history(ArbitrationEvent.class)).hasSize(2);
        ArbitrationEvent restored = EventAsserts.assertEvent(events.history(ArbitrationEvent.class).get(1),
                DcisChange.UPDATED, JUDGE_ID, null,
                HistoryEntries.change(HistoryOwner.of(arbitration), HistoryAction.RESTORED));
        assertThat(restored.arbitration().isDeleted()).isFalse();
    }

    @Test
    void restoringWithABarredJudgePublishesTheReleaseAsASecondEvent() {
        Arbitration deleted = stored(arbitration().toBuilder().deleted(NOW).build());
        when(assignment.isBarred(any(), eq(JUDGE_ID))).thenReturn(true);

        service.restore(deleted.getId(), ADMIN);

        assertThat(events.history(ArbitrationEvent.class)).extracting(ArbitrationEvent::change)
                .containsExactly(DcisChange.UPDATED, DcisChange.UPDATED);
        assertThat(events.history(ArbitrationEvent.class).get(0).history().entries()).containsExactly(
                HistoryEntries.change(HistoryOwner.of(deleted), HistoryAction.RESTORED));
        assertThat(events.history(ArbitrationEvent.class).get(1).history().entries()).containsExactly(
                HistoryEntries.action(HistoryOwner.of(deleted), HistoryAction.JUDGE_BARRED, JUDGE_ID));
    }

    @Test
    void assigningAJudgeByHandPublishesAJudgeAssignedEvent() {
        Arbitration arbitration = stored(arbitration().toBuilder().judge(null).build());

        Arbitration result = service.assignJudge(arbitration.getId(), OTHER_JUDGE_ID, arbitration.getJudge(), ADMIN);

        ArbitrationEvent event = EventAsserts.assertEvent(events.single(ArbitrationEvent.class),
                DcisChange.JUDGE_ASSIGNED, ArbitrationFixtures.ADMIN_ID, null,
                HistoryEntries.action(HistoryOwner.of(result), HistoryAction.JUDGE_ASSIGNED, OTHER_JUDGE_ID));
        assertThat(event.arbitration().getJudge()).isEqualTo(OTHER_JUDGE_ID);
        assertThat(events.all).extracting(published -> published.getClass().getSimpleName())
                .containsExactly("ArbitrationEvent", "ArbitrationJudgeAssigned");
    }

    @Test
    void addingAndRemovingAPairPublishUpdatedEventsWithTheNormalisedPair() {
        Arbitration arbitration = stored(arbitration());

        Arbitration added = service.addBlock(arbitration.getId(), RESPONDENT_ID, CLAIMANT_ID, OTHER_JUDGE);
        ArbitrationBlock block = added.block(CLAIMANT_ID, RESPONDENT_ID).orElseThrow();
        Arbitration removed = service.removeBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID, ADMIN);

        assertThat(events.history(ArbitrationEvent.class)).hasSize(2);
        ArbitrationEvent addedEvent = EventAsserts.assertEvent(events.history(ArbitrationEvent.class).get(0),
                DcisChange.UPDATED, OTHER_JUDGE_ID, null, HistoryEntries.action(HistoryOwner.of(added),
                        HistoryAction.BLOCK_ADDED, block.first(), block.second()));
        assertThat(addedEvent.arbitration().getBlocklist()).hasSize(1);
        ArbitrationEvent removedEvent = EventAsserts.assertEvent(events.history(ArbitrationEvent.class).get(1),
                DcisChange.UPDATED, ArbitrationFixtures.ADMIN_ID, null, HistoryEntries.action(
                        HistoryOwner.of(removed), HistoryAction.BLOCK_REMOVED, block.first(), block.second()));
        assertThat(removedEvent.arbitration().getBlocklist()).isEmpty();
    }

    @Test
    void useCasesThatChangeNothingPublishNoEvent() {
        Arbitration arbitration = stored(arbitration());

        service.assignJudge(arbitration.getId(), JUDGE_ID, JUDGE_ID, ADMIN);
        service.removeBlock(arbitration.getId(), CLAIMANT_ID, RESPONDENT_ID, ADMIN);
        service.delete(UUID.randomUUID(), ADMIN);
        service.restore(arbitration.getId(), JUDGE);

        assertThat(events.all).isEmpty();
    }

    /** What a page shows of the stored arbitration. */
    private static ArbitrationShown shown(final Arbitration arbitration) {
        return new ArbitrationShown(arbitration.getClaim(), arbitration.partyIds(), arbitration.getJudgment());
    }
}
