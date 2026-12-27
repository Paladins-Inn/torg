/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent.OwnerChange;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Assigning an operative to another owner (ADR-041): who may do it, that every state qualifies, which profiles qualify,
 * and the one event of the change; the use case itself writes no history (ADR-053). All data is synthetic.
 */
@ExtendWith(MockitoExtension.class)
class OperativeOwnerServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T08:00:00Z"), ZoneOffset.UTC);
    private static final String FACTION = "syn-alpha";
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final OperativeCaller JUDGE = new OperativeCaller("syn-judge", Set.of("JUDGE"),
            UUID.fromString("00000000-0000-4000-8000-0000000000c1"));
    private static final OperativeCaller ADMIN = new OperativeCaller("syn-admin", Set.of("ADMIN"),
            UUID.fromString("00000000-0000-4000-8000-0000000000c2"));
    private static final UUID FORMER = UUID.fromString("00000000-0000-4000-8000-0000000000c4");
    private static final OperativeCaller PLAYER = new OperativeCaller("syn-player", Set.of("HANDLER"),
            UUID.fromString("00000000-0000-4000-8000-0000000000c5"));
    private static final OperativeCaller COMMANDER = new OperativeCaller("syn-commander", Set.of("COMMANDER"),
            UUID.fromString("00000000-0000-4000-8000-0000000000c6"));
    private static final OperativeCaller ORGA = new OperativeCaller("syn-orga", Set.of("ORGA"),
            UUID.fromString("00000000-0000-4000-8000-0000000000c3"));

    @Mock
    private OperativePersistencePort operatives;
    @Mock
    private UserProfilePersistencePort profiles;
    @Mock
    private OperativePortraitPort portraits;
    @Mock
    private ImageReferencePort references;

    private TitleImages images;
    private ArbitrationFixtures.RecordingEvents events;
    private OperativeOwnerService service;
    private Operative ownerless;
    private UserProfile handler;

    @BeforeEach
    void setUp() {
        events = new ArbitrationFixtures.RecordingEvents();
        images = new TitleImages(portraits, references);
        service = new OperativeOwnerService(operatives, profiles, images, events, CLOCK);
        ownerless = Operative.newFor(FACTION, UUID.randomUUID(), CLOCK).toBuilder().name("Syn Runner").version(5)
                .build().releaseToOrganisation(CLOCK).reactivate(CLOCK);
        handler = UserProfile.newFor(ISSUER, "sub-syn-handler", "syn-handler", "SYN Handler", null,
                EnumSet.of(UserRole.HANDLER), CLOCK);
    }

    @Test
    void requiresAllCollaborators() {
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeOwnerService(null, profiles, images, events, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeOwnerService(operatives, null, images, events, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeOwnerService(operatives, profiles, null, events, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeOwnerService(operatives, profiles, images, null, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeOwnerService(operatives, profiles, images, events, null));
    }

    /** Every state with and without an owner, for ORGA, JUDGE, and ADMIN. */
    private static List<Operative> everyState() {
        Operative owned = Operative.newFor(FACTION, FORMER, CLOCK).toBuilder().name("Syn Runner").version(5)
                .description("Syn text").build();
        Operative ownerless = owned.toBuilder().owner(null).build();
        return List.of(owned, owned.retire(CLOCK), owned.pseudonymize(CLOCK), ownerless, ownerless.retire(CLOCK),
                ownerless.pseudonymize(CLOCK));
    }

    @Test
    void orgaJudgesAndAdminsAssignEveryOperativeAndItsStateStays() {
        when(profiles.findById(handler.getId())).thenReturn(Optional.of(handler));
        when(operatives.save(any(Operative.class))).thenAnswer(invocation -> invocation.getArgument(0));
        for (OperativeCaller caller : new OperativeCaller[] {ORGA, JUDGE, ADMIN}) {
            for (Operative stored : everyState()) {
                when(operatives.findById(stored.getId())).thenReturn(Optional.of(stored));

                Operative result = service.assignOwner(FACTION, stored.getId(), handler.getId(), null, caller);

                assertThat(result.getOwner()).isEqualTo(handler.getId());
                assertThat(result.getName()).isEqualTo(stored.getName());
                assertThat(result.getDescription()).isEqualTo(stored.getDescription());
                assertThat(result.getDeleted()).as("not reactivated").isEqualTo(stored.getDeleted());
                assertThat(result.getVersion()).as("compared again by the persistence").isEqualTo(5);
                assertThat(result.getModified()).isEqualTo(OffsetDateTime.now(CLOCK));
                assertThat(events.all.getLast()).isEqualTo(new OperativeEvent(DcisChange.UPDATED, result,
                        EventHistory.of(caller.profileId(), null),
                        new OwnerChange(stored.getOwner(), handler.getId())));
            }
        }
        assertThat(events.all).as("one event per assignment").hasSize(3 * everyState().size());
        verifyNoInteractions(portraits);
    }

    @Test
    void theEventCarriesTheTextOfTheUserAsItIs() {
        when(operatives.findById(ownerless.getId())).thenReturn(Optional.of(ownerless));
        when(profiles.findById(handler.getId())).thenReturn(Optional.of(handler));
        when(operatives.save(any(Operative.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Operative result = service.assignOwner(FACTION, ownerless.getId(), handler.getId(), "  Back to its player ",
                JUDGE);

        verify(operatives).save(any(Operative.class));
        assertThat(events.all).containsExactly(
                new OperativeEvent(DcisChange.UPDATED, result,
                EventHistory.of(JUDGE.profileId(), "  Back to its player "), new OwnerChange(null, handler.getId())));
    }

    @Test
    void anUploadedPortraitGoesToTheNewOwner() {
        String portrait = "/images/" + UUID.randomUUID();
        Operative owned = everyState().getFirst().toBuilder().portraitUrl(portrait).build();
        when(operatives.findById(owned.getId())).thenReturn(Optional.of(owned));
        when(profiles.findById(handler.getId())).thenReturn(Optional.of(handler));
        when(operatives.save(any(Operative.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.assignOwner(FACTION, owned.getId(), handler.getId(), null, ORGA).getPortraitUrl())
                .isEqualTo(portrait);

        verify(portraits).handOver(portrait, FORMER, handler.getId());

        // Another data object uses the image: the operative gets a copy.
        String copy = "/images/" + UUID.randomUUID();
        when(references.isReferencedElsewhere(portrait, owned.getId())).thenReturn(true);
        when(portraits.copy(portrait, FORMER, handler.getId())).thenReturn(Optional.of(copy));
        assertThat(service.assignOwner(FACTION, owned.getId(), handler.getId(), null, ORGA).getPortraitUrl())
                .isEqualTo(copy);
    }

    @Test
    void assigningThePresentOwnerAgainChangesNothing() {
        for (Operative stored : everyState().subList(0, 3)) {
            when(operatives.findById(stored.getId())).thenReturn(Optional.of(stored));

            assertThat(service.assignOwner(FACTION, stored.getId(), FORMER, "Syn text", ORGA)).isSameAs(stored);
        }
        verify(operatives, never()).save(any(Operative.class));
        verifyNoInteractions(profiles);
        assertThat(events.all).isEmpty();
    }

    @Test
    void theCandidatesAreAllActiveHandlersForWhoeverAssignsOperatives() {
        when(profiles.findAll(new UserProfileSearch(UserRole.HANDLER, true, null, null, false)))
                .thenReturn(List.of(handler));

        for (OperativeCaller caller : new OperativeCaller[] {ORGA, JUDGE, ADMIN}) {
            assertThat(service.candidates(caller)).containsExactly(handler);
        }
        for (OperativeCaller caller : new OperativeCaller[] {PLAYER, COMMANDER, OperativeCaller.anonymous()}) {
            assertThatThrownBy(() -> service.candidates(caller)).isInstanceOf(OperativeAccessDeniedException.class);
        }
    }

    @Test
    void noPlayerEverAssignsAnOperative() {
        OperativeCaller owner = new OperativeCaller("syn-former", Set.of("HANDLER"), FORMER);
        OperativeCaller target = new OperativeCaller("syn-handler", Set.of("HANDLER"), handler.getId());
        for (Operative stored : everyState()) {
            when(operatives.findById(stored.getId())).thenReturn(Optional.of(stored));
            for (OperativeCaller caller : new OperativeCaller[] {owner, target, PLAYER, COMMANDER,
                    OperativeCaller.anonymous()}) {
                assertThatThrownBy(() -> service.assignOwner(FACTION, stored.getId(), handler.getId(), null, caller))
                        .isInstanceOf(OperativeAccessDeniedException.class);
            }
        }
        verify(operatives, never()).save(any(Operative.class));
        assertThat(events.all).isEmpty();
    }

    @Test
    void anOperativeOfAnotherFactionOrAMissingOneIsNotFound() {
        when(operatives.findById(ownerless.getId())).thenReturn(Optional.of(ownerless));
        UUID missing = UUID.randomUUID();
        when(operatives.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.assignOwner("syn-beta", ownerless.getId(), handler.getId(), null, JUDGE))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThatThrownBy(() -> service.assignOwner(FACTION, missing, handler.getId(), null, JUDGE))
                .isInstanceOf(OperativeNotFoundException.class);
    }

    @Test
    void theNewOwnerIsAnActiveProfileWithTheRoleHandler() {
        when(operatives.findById(ownerless.getId())).thenReturn(Optional.of(ownerless));
        UUID unknown = UUID.randomUUID();
        when(profiles.findById(unknown)).thenReturn(Optional.empty());
        UserProfile deactivated = handler.delete(CLOCK);
        when(profiles.findById(deactivated.getId())).thenReturn(Optional.of(deactivated));
        UserProfile commander = UserProfile.newFor(ISSUER, "sub-syn-cmd", "syn-cmd", "SYN Commander", null,
                EnumSet.of(UserRole.COMMANDER), CLOCK);
        when(profiles.findById(commander.getId())).thenReturn(Optional.of(commander));

        assertThat(violations(null)).containsExactly(Violation.of("owner", Violation.REQUIRED));
        assertThat(violations(unknown)).containsExactly(Violation.of("owner", UserProfilePolicy.UNKNOWN_USER, unknown));
        assertThat(violations(deactivated.getId()))
                .containsExactly(Violation.of("owner", UserProfilePolicy.UNKNOWN_USER, deactivated.getId()));
        assertThat(violations(commander.getId()))
                .containsExactly(Violation.of("owner", Violation.NOT_A_HANDLER, commander.getId()));
        // The violations are logged: they name the profile by its id, never by its name (ADR-022).
        assertThat(violations(commander.getId())).allSatisfy(violation -> assertThat(violation.args())
                .doesNotContain("SYN Commander", "syn-cmd"));
        verify(operatives, never()).existsByOwnerAndName(any(), any(), any());
        verify(operatives, never()).save(any(Operative.class));
    }

    @Test
    void theNewOwnerMustNotOwnAnOperativeOfTheSameNameAndTheTextHasALimit() {
        when(operatives.findById(ownerless.getId())).thenReturn(Optional.of(ownerless));
        when(profiles.findById(handler.getId())).thenReturn(Optional.of(handler));
        when(operatives.existsByOwnerAndName(handler.getId(), ownerless.getName(), ownerless.getId()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.assignOwner(FACTION, ownerless.getId(), handler.getId(),
                "x".repeat(HistoryEntry.MAX_DATA_LENGTH + 1), JUDGE))
                .isInstanceOfSatisfying(InvalidOperativeException.class, invalid -> assertThat(invalid.violationCodes())
                        .extracting(Violation::field).containsExactly("name", "historyEntry"));
        verify(operatives, never()).save(any(Operative.class));
    }

    @Test
    void aRefusedAssignmentPublishesNoEvent() {
        when(operatives.findById(ownerless.getId())).thenReturn(Optional.of(ownerless));

        assertThatThrownBy(() -> service.assignOwner(FACTION, ownerless.getId(), handler.getId(), null, PLAYER))
                .isInstanceOf(OperativeAccessDeniedException.class);

        assertThat(events.all).isEmpty();
    }

    private java.util.List<Violation> violations(final UUID owner) {
        try {
            service.assignOwner(FACTION, ownerless.getId(), owner, null, ADMIN);
        } catch (InvalidOperativeException invalid) {
            return invalid.violationCodes();
        }
        throw new AssertionError("no violation for " + owner);
    }
}
