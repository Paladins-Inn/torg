/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPseudonymization;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Visibility, manual entries, and default texts of the history (ADR-053) and the rule for deleted entries (ADR-007).
 */
@ExtendWith(MockitoExtension.class)
class HistoryServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final PageRequest PAGE = new PageRequest(0, 20);
    private static final Map<String, String> BUNDLE = Map.of(
            "history.owner.operative", "operative",
            "history.default.created", "Created %s",
            "history.default.modified", "Modified %s",
            "history.default.deleted", "Deleted %s",
            "history.default.retired", "Retired %s");
    private static final HistoryTextPort TEXTS = (key, arguments) -> BUNDLE.get(key).formatted(arguments);

    private static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();
    private static final UUID OWNER_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    private static final UUID OTHER_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a2");
    private static final UUID HANDLER_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a3");
    private static final UUID ORGA_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a4");
    private static final UUID JUDGE_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a5");
    private static final UUID ADMIN_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a6");
    private static final OperativeCaller OWNER = new OperativeCaller("tester42", Set.of("PLAYER"), OWNER_ID);
    private static final OperativeCaller OTHER = new OperativeCaller("someone", Set.of("PLAYER"), OTHER_ID);
    private static final OperativeCaller HANDLER = new OperativeCaller("handler", Set.of("HANDLER"), HANDLER_ID);
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"), ORGA_ID);
    private static final OperativeCaller JUDGE = new OperativeCaller("judge", Set.of("JUDGE"), JUDGE_ID);
    private static final OperativeCaller ADMIN = new OperativeCaller("admin", Set.of("ADMIN"), ADMIN_ID);
    private static final OperativeCaller NO_PROFILE = new OperativeCaller("no-profile", Set.of("HANDLER"));

    @Mock
    private HistoryPersistencePort persistence;

    private HistoryService service;
    private HistoryOwner owner;

    @BeforeEach
    void setUp() {
        service = new HistoryService(persistence, TEXTS, CLOCK);
        owner = new HistoryOwner(HistoryOwnerType.OPERATIVE, UUID.randomUUID(), OWNER_ID);
    }

    @Test
    void requiresAllCollaborators() {
        assertThatNullPointerException().isThrownBy(() -> new HistoryService(null, TEXTS, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new HistoryService(persistence, null, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new HistoryService(persistence, TEXTS, null));
        assertThatNullPointerException().isThrownBy(() -> new HistoryOwner(null, UUID.randomUUID(), null));
        assertThatNullPointerException().isThrownBy(() -> new HistoryOwner(HistoryOwnerType.OPERATIVE, null, null));
    }

    // ---- visibility ----

    private void expectFind(final Set<HistoryType> types, final UUID privateCreator, final boolean deleted) {
        when(persistence.find(HistoryOwnerType.OPERATIVE, owner.id(), types, privateCreator, deleted, PAGE))
                .thenReturn(new Page<>(List.of(), 0, 20, 0));
    }

    @Test
    void everybodyReadsPublicEntriesAndSignedInUsersTheirOwnPrivateOnes() {
        expectFind(EnumSet.of(HistoryType.PUBLIC), null, false);
        expectFind(EnumSet.of(HistoryType.PUBLIC), OTHER_ID, false);
        expectFind(EnumSet.of(HistoryType.PUBLIC), HANDLER_ID, false);

        assertThat(service.history(owner, null, false, PAGE, ANONYMOUS).content()).isEmpty();
        assertThat(service.history(owner, null, false, PAGE, NO_PROFILE).content())
                .as("a caller without profile reads no private entries").isEmpty();
        assertThat(service.history(owner, null, false, PAGE, OTHER).content()).isEmpty();
        assertThat(service.history(owner, null, false, PAGE, HANDLER).content()).isEmpty();
    }

    @Test
    void theControllingUserReadsAllPrivateEntries() {
        expectFind(EnumSet.of(HistoryType.PUBLIC, HistoryType.PRIVATE), null, false);

        assertThat(service.history(owner, null, false, PAGE, OWNER).totalElements()).isZero();
    }

    /** After an assignment: private entries since then and the own ones; older creators stay hidden (ADR-041). */
    @Test
    void aNewOwnerReadsPrivateEntriesOnlySinceTheAssignment() {
        OffsetDateTime since = OffsetDateTime.now(CLOCK);
        HistoryOwner assigned = new HistoryOwner(HistoryOwnerType.OPERATIVE, owner.id(), OWNER_ID, since, false);
        HistoryEntry older = entry(OTHER_ID, since.minusNanos(1000));
        HistoryEntry own = entry(OWNER_ID, since.minusDays(1));
        HistoryEntry first = entry(OTHER_ID, since);
        HistoryEntry later = entry(ORGA_ID, since.plusDays(1));
        when(persistence.findForController(HistoryOwnerType.OPERATIVE, owner.id(), EnumSet.of(HistoryType.PUBLIC),
                OWNER_ID, since, false, PAGE)).thenReturn(new Page<>(List.of(later, first, older, own), 0, 20, 4));

        Page<HistoryEntry> result = service.history(assigned, null, false, PAGE, OWNER);

        assertThat(result.content()).extracting(HistoryEntry::getCreator)
                .containsExactly(ORGA_ID, OTHER_ID, null, OWNER_ID);
        assertThat(result.content()).extracting(HistoryEntry::getData).as("the text stays").containsOnly("Syn entry");
        assertThat(result.totalElements()).isEqualTo(4);
    }

    @Test
    void theTypeFilterKeepsTheLimitOfTheAssignment() {
        OffsetDateTime since = OffsetDateTime.now(CLOCK);
        HistoryOwner assigned = new HistoryOwner(HistoryOwnerType.OPERATIVE, owner.id(), OWNER_ID, since, false);
        Page<HistoryEntry> older = new Page<>(List.of(entry(OTHER_ID, since.minusDays(1))), 0, 20, 1);
        when(persistence.findForController(HistoryOwnerType.OPERATIVE, owner.id(), EnumSet.noneOf(HistoryType.class),
                OWNER_ID, since, false, PAGE)).thenReturn(new Page<>(List.of(), 0, 20, 0));
        expectFind(EnumSet.noneOf(HistoryType.class), null, false);
        when(persistence.find(HistoryOwnerType.OPERATIVE, owner.id(), EnumSet.of(HistoryType.PUBLIC), null, false, PAGE))
                .thenReturn(older);

        assertThat(service.history(assigned, HistoryType.PRIVATE, false, PAGE, OWNER).content()).isEmpty();
        assertThat(service.history(assigned, HistoryType.SECRET, false, PAGE, OWNER).content()).isEmpty();
        assertThat(service.history(assigned, HistoryType.PUBLIC, false, PAGE, OWNER).content())
                .extracting(HistoryEntry::getCreator).containsOnlyNulls();
    }

    /** The time is unknown: the history has to show that nobody owned the operative before (ADR-053). */
    @Test
    void anOwnerSinceAnUnknownTimeReadsPrivateEntriesOnlyAsTheFirstOwner() {
        Operative operative = Operative.newFor(OWNER_ID, CLOCK);
        HistoryOwner unknown = HistoryOwner.of(operative.toBuilder().id(owner.id()).ownerSince(null).build());
        HistoryEntry foreign = entry(OTHER_ID, OffsetDateTime.now(CLOCK));
        when(persistence.find(HistoryOwnerType.OPERATIVE, owner.id(), EnumSet.of(HistoryType.PUBLIC), OWNER_ID, false,
                PAGE)).thenReturn(new Page<>(List.of(foreign), 0, 20, 1));
        when(persistence.find(HistoryOwnerType.OPERATIVE, owner.id(), EnumSet.of(HistoryType.PUBLIC,
                HistoryType.PRIVATE), null, false, PAGE)).thenReturn(new Page<>(List.of(foreign), 0, 20, 1));

        assertThat(service.history(unknown, null, false, PAGE, OWNER).content())
                .extracting(HistoryEntry::getCreator).as("like every other reader").containsOnlyNulls();

        when(persistence.isFirstController(HistoryOwnerType.OPERATIVE, owner.id(), OWNER_ID)).thenReturn(true);
        assertThat(service.history(unknown, null, false, PAGE, OWNER).content())
                .extracting(HistoryEntry::getCreator).as("the whole history").containsExactly(OTHER_ID);
        assertThat(HistoryOwner.of(operative).controllerSince()).isEqualTo(operative.getCreated());
        assertThat(HistoryOwner.of(operative).sinceUnknown()).isFalse();
        assertThat(HistoryOwner.of(Operative.newFor(null, CLOCK)).sinceUnknown()).as("nobody owns it").isFalse();
    }

    @Test
    void anAssignmentLimitsNeitherTheManagersNorTheOwnEntriesOfTheFormerOwner() {
        HistoryOwner assigned = new HistoryOwner(HistoryOwnerType.OPERATIVE, owner.id(), OWNER_ID,
                OffsetDateTime.now(CLOCK), false);
        OperativeCaller orgaAsOwner = new OperativeCaller("orga", Set.of("ORGA"), OWNER_ID);
        expectFind(EnumSet.allOf(HistoryType.class), null, false);
        expectFind(EnumSet.of(HistoryType.PUBLIC), OTHER_ID, false);

        for (OperativeCaller caller : List.of(ORGA, JUDGE, ADMIN, orgaAsOwner)) {
            assertThat(service.history(assigned, null, false, PAGE, caller).totalElements()).isZero();
        }
        // The former owner is any other reader: public entries and the private ones it created.
        assertThat(service.history(assigned, null, false, PAGE, OTHER).totalElements()).isZero();
        verify(persistence, never()).findForController(any(), any(), any(), any(), any(), anyBoolean(), any());
    }

    private HistoryEntry entry(final UUID creator, final OffsetDateTime created) {
        return HistoryEntry.builder().id(UUID.randomUUID()).ownerType(HistoryOwnerType.OPERATIVE).ownerId(owner.id())
                .creator(creator).type(HistoryType.PUBLIC).data("Syn entry").created(created).build();
    }

    // ---- erasure at the deletion of an operative ----

    private static final HistoryTextPort ENGLISH = (key, arguments) -> switch (key) {
        case "history.owner.operative" -> "operative";
        case "history.owner.briefing" -> "briefing";
        case "history.owner.report" -> "report";
        default -> key.startsWith("history.operative.") ? key.substring(18) + " for " + arguments[0] + " (" + arguments[1]
                + ")" : key.substring(16) + " " + arguments[0];
    };

    @Test
    void theTypedTextsOfTheOwnerAreErasedAndTheDefaultTextsStay() {
        HistoryService english = new HistoryService(persistence, ENGLISH, CLOCK);
        HistoryEntry typed = text("Renamed from Old Name");
        HistoryEntry imitation = text("registered for briefing (Old Name)");
        when(persistence.findByCreator(HistoryOwnerType.OPERATIVE, owner.id(), OWNER_ID)).thenReturn(List.of(typed,
                text("created operative"), text("modified operative"), text("deleted operative"),
                text("retired operative"), text("restored operative"), text("owner_assigned operative"),
                text("registered for briefing (" + UUID.randomUUID() + ")"),
                text("declined for report (" + UUID.randomUUID() + ")"), text(HistoryEntry.ERASED_DATA), imitation));
        when(persistence.replaceTexts(List.of(typed.getId(), imitation.getId()), HistoryEntry.ERASED_DATA,
                OffsetDateTime.now(CLOCK))).thenReturn(2);

        assertThat(english.eraseTypedTexts(owner)).isEqualTo(2);
    }

    @Test
    void withoutTypedTextsOrWithoutAnOwnerNothingIsErased() {
        HistoryService english = new HistoryService(persistence, ENGLISH, CLOCK);
        when(persistence.findByCreator(HistoryOwnerType.OPERATIVE, owner.id(), OWNER_ID))
                .thenReturn(List.of(text("created operative")));

        assertThat(english.eraseTypedTexts(owner)).isZero();
        assertThat(english.eraseTypedTexts(new HistoryOwner(HistoryOwnerType.OPERATIVE, UUID.randomUUID(), null)))
                .isZero();
        verify(persistence, never()).replaceTexts(any(), any(), any());
    }

    private static HistoryEntry text(final String data) {
        return HistoryEntry.builder().id(UUID.randomUUID()).data(data).build();
    }

    @Test
    void adminJudgeAndOrgaReadEverything() {
        expectFind(EnumSet.allOf(HistoryType.class), null, false);

        for (OperativeCaller caller : List.of(ORGA, JUDGE, ADMIN)) {
            assertThat(service.history(owner, null, false, PAGE, caller).totalElements()).isZero();
        }
        verify(persistence, org.mockito.Mockito.times(3)).find(HistoryOwnerType.OPERATIVE, owner.id(),
                EnumSet.allOf(HistoryType.class), null, false, PAGE);
    }

    @Test
    void theTypeFilterNarrowsTheVisibleTypes() {
        expectFind(EnumSet.noneOf(HistoryType.class), null, false);
        expectFind(EnumSet.noneOf(HistoryType.class), OTHER_ID, false);
        expectFind(EnumSet.of(HistoryType.PRIVATE), null, false);
        expectFind(EnumSet.of(HistoryType.SECRET), null, false);

        // a player sees no secret entries and only own private ones
        service.history(owner, HistoryType.SECRET, false, PAGE, OTHER);
        service.history(owner, HistoryType.PRIVATE, false, PAGE, OTHER);
        // the controlling user sees all private entries, ORGA the secret ones
        service.history(owner, HistoryType.PRIVATE, false, PAGE, OWNER);
        service.history(owner, HistoryType.SECRET, false, PAGE, ORGA);

        verify(persistence).find(HistoryOwnerType.OPERATIVE, owner.id(), EnumSet.noneOf(HistoryType.class), null,
                false, PAGE);
        verify(persistence).find(HistoryOwnerType.OPERATIVE, owner.id(), EnumSet.noneOf(HistoryType.class),
                OTHER_ID, false, PAGE);
    }

    // ---- deleted entries (ADR-007) ----

    @Test
    void onlyAdminJudgeAndOrgaMayAskForDeletedEntries() {
        expectFind(EnumSet.allOf(HistoryType.class), null, true);

        for (OperativeCaller caller : List.of(ORGA, JUDGE, ADMIN)) {
            service.history(owner, null, true, PAGE, caller);
            assertThat(DeletedEntries.mayInclude(caller)).isTrue();
        }
        for (OperativeCaller caller : List.of(ANONYMOUS, OWNER, HANDLER)) {
            assertThat(DeletedEntries.mayInclude(caller)).isFalse();
            assertThatThrownBy(() -> service.history(owner, null, true, PAGE, caller))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        assertThat(DeletedEntries.require(false, ANONYMOUS, owner.id())).isFalse();
        assertThat(DeletedEntries.require(true, ADMIN, owner.id())).isTrue();
    }

    // ---- manual entries ----

    @Test
    void theRolesDecideWhichTypesAreAdded() {
        assertThat(service.allowedTypes(JUDGE)).containsExactly(HistoryType.PUBLIC, HistoryType.PRIVATE,
                HistoryType.SECRET);
        assertThat(service.allowedTypes(ADMIN)).containsExactly(HistoryType.PUBLIC, HistoryType.PRIVATE,
                HistoryType.SECRET);
        assertThat(service.allowedTypes(ORGA)).containsExactly(HistoryType.PRIVATE, HistoryType.SECRET);
        assertThat(service.allowedTypes(HANDLER)).containsExactly(HistoryType.PUBLIC, HistoryType.PRIVATE);
        assertThat(service.allowedTypes(new OperativeCaller("both", Set.of("HANDLER", "ORGA"))))
                .containsExactly(HistoryType.PUBLIC, HistoryType.PRIVATE, HistoryType.SECRET);
        assertThat(service.allowedTypes(OWNER)).isEmpty();
        assertThat(service.allowedTypes(ANONYMOUS)).isEmpty();
    }

    @Test
    void allowedRolesAddEntriesAsTheirCreator() {
        when(persistence.append(any())).thenAnswer(invocation -> invocation.getArgument(0));

        HistoryEntry entry = service.add(owner, HistoryType.SECRET, "  Synthetic ruling  ", JUDGE);

        assertThat(entry.getCreator()).isEqualTo(JUDGE_ID);
        assertThat(entry.getType()).isEqualTo(HistoryType.SECRET);
        assertThat(entry.getData()).isEqualTo("Synthetic ruling");
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.OPERATIVE);
        assertThat(entry.getOwnerId()).isEqualTo(owner.id());
        assertThat(entry.getCreated()).isEqualTo(OffsetDateTime.now(CLOCK));
        assertThat(service.add(owner, HistoryType.PUBLIC, "Synthetic note", HANDLER).getType())
                .isEqualTo(HistoryType.PUBLIC);
        assertThat(service.add(owner, HistoryType.PRIVATE, "Synthetic note", ORGA).getType())
                .isEqualTo(HistoryType.PRIVATE);
    }

    @Test
    void forbiddenTypesAndRolesAreDenied() {
        assertThatThrownBy(() -> service.add(owner, HistoryType.SECRET, "Hidden", HANDLER))
                .isInstanceOf(OperativeAccessDeniedException.class);
        assertThatThrownBy(() -> service.add(owner, HistoryType.PUBLIC, "Loud", ORGA))
                .isInstanceOf(OperativeAccessDeniedException.class);
        for (OperativeCaller caller : List.of(OWNER, OTHER, ANONYMOUS)) {
            for (HistoryType type : new HistoryType[] {HistoryType.PUBLIC, null}) {
                assertThatThrownBy(() -> service.add(owner, type, "Mine", caller))
                        .isInstanceOf(OperativeAccessDeniedException.class);
            }
        }
        verify(persistence, never()).append(any());
    }

    @Test
    void entriesNeedATypeAndAText() {
        assertThatThrownBy(() -> service.add(owner, null, null, JUDGE))
                .isInstanceOf(InvalidOperativeException.class)
                .satisfies(error -> assertThat(((InvalidOperativeException) error).violationCodes())
                        .containsExactly(Violation.of("type", Violation.REQUIRED),
                                Violation.of("data", Violation.REQUIRED)));
        assertThatThrownBy(() -> service.add(owner, HistoryType.PUBLIC, "  ", JUDGE))
                .isInstanceOf(InvalidOperativeException.class);
        assertThatThrownBy(() -> service.add(owner, HistoryType.PUBLIC, "x".repeat(5001), JUDGE))
                .isInstanceOf(InvalidOperativeException.class)
                .satisfies(error -> assertThat(((InvalidOperativeException) error).violationCodes())
                        .containsExactly(Violation.of("data", Violation.LENGTH, 1, 5000)));
        verifyNoInteractions(persistence);
    }

    // ---- entries of changes ----

    @Test
    void theDefaultTextNamesTheUseCaseAndTheDataObject() {
        assertThat(service.defaultText(HistoryOwnerType.OPERATIVE, HistoryAction.CREATED))
                .isEqualTo("Created operative");
        assertThat(service.defaultText(HistoryOwnerType.OPERATIVE, HistoryAction.RETIRED))
                .isEqualTo("Retired operative");
        verifyNoInteractions(persistence);
    }

    @Test
    void textsOfChangesHaveALimit() {
        assertThat(HistoryEntry.violationsOf("historyEntry", null)).isEmpty();
        assertThat(HistoryEntry.violationsOf("historyEntry", "x".repeat(5000))).isEmpty();
        assertThat(HistoryEntry.violationsOf("historyEntry", "x".repeat(5001)))
                .containsExactly(Violation.of("historyEntry", Violation.LENGTH, 1, 5000));
    }

    @Test
    void entriesAreAppended() {
        ArgumentCaptor<HistoryEntry> appended = ArgumentCaptor.forClass(HistoryEntry.class);
        when(persistence.append(appended.capture())).thenAnswer(invocation -> invocation.getArgument(0));

        service.add(owner, HistoryType.PRIVATE, "Synthetic note", HANDLER);

        assertThat(appended.getValue().getCreator()).isEqualTo(HANDLER_ID);
        verify(persistence, never()).find(any(), any(), any(), any(), anyBoolean(), eq(PAGE));
    }

    // ---- creator visibility and pseudonymization (ADR-053, ADR-041) ----

    @Test
    void onlyPrivilegedCallersTheControllerAndTheCreatorSeeTheCreator() {
        HistoryEntry byHandler = HistoryEntry.of(HistoryOwnerType.OPERATIVE, owner.id(), HANDLER_ID,
                HistoryType.PUBLIC, "handler note", CLOCK);
        HistoryEntry byJudge = HistoryEntry.of(HistoryOwnerType.OPERATIVE, owner.id(), JUDGE_ID,
                HistoryType.PUBLIC, "judge note", CLOCK);
        when(persistence.find(eq(HistoryOwnerType.OPERATIVE), eq(owner.id()), any(), any(), eq(false), eq(PAGE)))
                .thenReturn(new Page<>(List.of(byHandler, byJudge), 0, 20, 2));

        for (OperativeCaller caller : List.of(ANONYMOUS, OTHER)) {
            assertThat(service.history(owner, null, false, PAGE, caller).content())
                    .extracting(HistoryEntry::getCreator).containsExactly(null, null);
        }
        Page<HistoryEntry> handler = service.history(owner, null, false, PAGE, HANDLER);
        assertThat(handler.content()).extracting(HistoryEntry::getCreator).containsExactly(HANDLER_ID, null);
        assertThat(handler.content()).extracting(HistoryEntry::getData).containsExactly("handler note", "judge note");
        assertThat(handler.totalElements()).isEqualTo(2);
        for (OperativeCaller caller : List.of(OWNER, ORGA, JUDGE, ADMIN)) {
            assertThat(service.history(owner, null, false, PAGE, caller).content())
                    .extracting(HistoryEntry::getCreator).containsExactly(HANDLER_ID, JUDGE_ID);
        }
    }

    @Test
    void thePseudonymizationRewritesTheEntriesOfTheFormerOwnerAndNeverNamesThem() {
        HistoryRecorder recorder = new HistoryRecorder(persistence, persistence::append, TEXTS, CLOCK);
        EventHistoryEntry requested = HistoryEntries.pseudonymization(owner);

        // The owner pseudonymizes the operative: the entry has no creator, so it never names the former owner.
        recorder.record(new OperativeEvent(DcisChange.DELETED, Operative.newFor(OWNER_ID, CLOCK),
                EventHistory.of(null, null, requested)));
        // An orga pseudonymizes it: the orga is the creator.
        recorder.record(new OperativeEvent(DcisChange.DELETED, Operative.newFor(OWNER_ID, CLOCK),
                EventHistory.of(ORGA_ID, null, requested)));

        assertThat(requested.pseudonymizedCreator()).isEqualTo(OWNER_ID);
        ArgumentCaptor<HistoryEntry> appended = ArgumentCaptor.forClass(HistoryEntry.class);
        ArgumentCaptor<HistoryPseudonymization> rewrites = ArgumentCaptor.forClass(HistoryPseudonymization.class);
        verify(persistence, org.mockito.Mockito.times(2)).append(appended.capture());
        verify(persistence, org.mockito.Mockito.times(2)).pseudonymize(rewrites.capture());
        HistoryEntry byOwner = appended.getAllValues().get(0);
        HistoryEntry byOrga = appended.getAllValues().get(1);
        assertThat(byOwner.getCreator()).as("the owner is not named, the data becomes the organisation's").isNull();
        assertThat(byOwner.getData()).isEqualTo("Deleted operative");
        assertThat(byOwner.getType()).isEqualTo(HistoryType.PUBLIC);
        assertThat(byOrga.getCreator()).isEqualTo(ORGA_ID);
        assertThat(rewrites.getAllValues()).containsOnly(new HistoryPseudonymization(HistoryOwnerType.OPERATIVE,
                owner.id(), OWNER_ID, "Removed by pseudonymization", OffsetDateTime.now(CLOCK)));
    }

    @Test
    void aManualEntryNeedsAUserProfileOfTheCaller() {
        assertThatThrownBy(() -> service.add(owner, HistoryType.PUBLIC, "Synthetic note", NO_PROFILE))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(persistence, never()).append(any());
    }

    @Test
    void anEntryOfNobodyHasNoCreatorToSee() {
        HistoryEntry organisation = HistoryEntry.of(HistoryOwnerType.OPERATIVE, owner.id(), null, HistoryType.PUBLIC,
                "organisation note", CLOCK);
        when(persistence.find(eq(HistoryOwnerType.OPERATIVE), eq(owner.id()), any(), any(), eq(false), eq(PAGE)))
                .thenReturn(new Page<>(List.of(organisation), 0, 20, 1));

        assertThat(service.history(owner, null, false, PAGE, HANDLER).content())
                .extracting(HistoryEntry::getCreator).containsExactly((UUID) null);
    }

    @Test
    void nobodyControlsAnOwnerWithoutController() {
        HistoryOwner nobodys = new HistoryOwner(HistoryOwnerType.OPERATIVE, UUID.randomUUID(), null);
        when(persistence.find(eq(HistoryOwnerType.OPERATIVE), eq(nobodys.id()), any(), any(), eq(false), eq(PAGE)))
                .thenReturn(new Page<>(List.of(), 0, 20, 0));

        service.history(nobodys, null, false, PAGE, OWNER);

        verify(persistence).find(HistoryOwnerType.OPERATIVE, nobodys.id(), EnumSet.of(HistoryType.PUBLIC),
                OWNER_ID, false, PAGE);
    }
}
