/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotAssignableException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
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

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Giving an operative without owner a new owner (ADR-041): who may do it, which operatives and profiles qualify, and
 * the history entry of the change (ADR-053). All data is synthetic.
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
    private static final OperativeCaller ORGA = new OperativeCaller("syn-orga", Set.of("ORGA"),
            UUID.fromString("00000000-0000-4000-8000-0000000000c3"));
    private static final HistoryTextPortStub TEXTS = new HistoryTextPortStub(Map.of(
            "history.owner.operative", "operative",
            "history.default.owner_assigned", "Assigned {0} to a new owner"));

    @Mock
    private OperativePersistencePort operatives;
    @Mock
    private UserProfilePersistencePort profiles;
    @Mock
    private HistoryPersistencePort historyPersistence;

    private ArbitrationFixtures.RecordingEvents events;
    private OperativeOwnerService service;
    private Operative ownerless;
    private UserProfile handler;

    @BeforeEach
    void setUp() {
        events = new ArbitrationFixtures.RecordingEvents(
                new HistoryRecorder(historyPersistence, historyPersistence::append, TEXTS, CLOCK));
        service = new OperativeOwnerService(operatives, profiles, events, CLOCK);
        ownerless = Operative.newFor(FACTION, UUID.randomUUID(), CLOCK).toBuilder().name("Syn Runner").version(5)
                .build().pseudonymize(CLOCK).reactivate(CLOCK);
        handler = UserProfile.newFor(ISSUER, "sub-syn-handler", "syn-handler", "SYN Handler", null,
                EnumSet.of(UserRole.HANDLER), CLOCK);
    }

    @Test
    void requiresAllCollaborators() {
        assertThatNullPointerException().isThrownBy(() -> new OperativeOwnerService(null, profiles, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new OperativeOwnerService(operatives, null, events, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new OperativeOwnerService(operatives, profiles, null, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new OperativeOwnerService(operatives, profiles, events, null));
    }

    @Test
    void judgesAndAdminsGiveAnOperativeWithoutOwnerTheProfileOfAHandler() {
        for (OperativeCaller caller : new OperativeCaller[] {JUDGE, ADMIN}) {
            when(operatives.findById(ownerless.getId())).thenReturn(Optional.of(ownerless));
            when(profiles.findById(handler.getId())).thenReturn(Optional.of(handler));
            when(operatives.save(any(Operative.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            Operative result = service.assignOwner(FACTION, ownerless.getId(), handler.getId(), null, caller);

            assertThat(result.getOwner()).isEqualTo(handler.getId());
            assertThat(result.getName()).isEqualTo(ownerless.getName());
            assertThat(result.getVersion()).as("compared again by the persistence").isEqualTo(5);
            assertThat(result.getModified()).isEqualTo(OffsetDateTime.now(CLOCK));
        }
        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(operatives, org.mockito.Mockito.times(2)).save(any(Operative.class));
        verify(historyPersistence, org.mockito.Mockito.times(2)).append(entry.capture());
        assertThat(entry.getValue().getData()).isEqualTo("Assigned operative to a new owner");
        assertThat(entry.getValue().getType()).isEqualTo(HistoryType.PUBLIC);
        assertThat(entry.getValue().getOwnerType()).isEqualTo(HistoryOwnerType.OPERATIVE);
        assertThat(entry.getValue().getOwnerId()).isEqualTo(ownerless.getId());
        assertThat(entry.getValue().getCreator()).isEqualTo(ADMIN.profileId());
        assertThat(entry.getValue().getData()).doesNotContain(handler.getId().toString())
                .doesNotContain(handler.getName());
    }

    @Test
    void theTextOfTheUserReplacesTheDefaultText() {
        when(operatives.findById(ownerless.getId())).thenReturn(Optional.of(ownerless));
        when(profiles.findById(handler.getId())).thenReturn(Optional.of(handler));
        when(operatives.save(any(Operative.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.assignOwner(FACTION, ownerless.getId(), handler.getId(), "  Back to its player ", JUDGE);

        ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
        verify(operatives).save(any(Operative.class));
        verify(historyPersistence).append(entry.capture());
        assertThat(entry.getValue().getData()).isEqualTo("Back to its player");
    }

    @Test
    void orgaTheFormerOwnerAndOthersAreDenied() {
        when(operatives.findById(ownerless.getId())).thenReturn(Optional.of(ownerless));
        for (OperativeCaller caller : new OperativeCaller[] {ORGA,
                new OperativeCaller("syn-player", Set.of("HANDLER"), UUID.randomUUID()),
                OperativeCaller.anonymous()}) {
            assertThatThrownBy(() -> service.assignOwner(FACTION, ownerless.getId(), handler.getId(), null, caller))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        verify(operatives, never()).save(any(Operative.class));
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
    void anOwnedRetiredOrFrozenOperativeGetsNoNewOwner() {
        Operative owned = ownerless.toBuilder().owner(UUID.randomUUID()).build();
        Operative frozen = ownerless.retire(CLOCK);
        for (Operative operative : new Operative[] {owned, frozen, owned.retire(CLOCK)}) {
            when(operatives.findById(operative.getId())).thenReturn(Optional.of(operative));

            assertThatThrownBy(() -> service.assignOwner(FACTION, operative.getId(), handler.getId(), null, JUDGE))
                    .isInstanceOf(OperativeNotAssignableException.class)
                    .hasMessageContaining(operative.getId().toString());
        }
        verify(operatives, never()).save(any(Operative.class));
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

    // ---- domain events (ADR-053): no use case skips its event ----

    @Test
    void assigningAnOwnerPublishesAnUpdatedEvent() {
        when(operatives.findById(ownerless.getId())).thenReturn(Optional.of(ownerless));
        when(profiles.findById(handler.getId())).thenReturn(Optional.of(handler));
        when(operatives.save(any(Operative.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Operative result = service.assignOwner(FACTION, ownerless.getId(), handler.getId(), " Back to its player ",
                JUDGE);

        OperativeEvent event = EventAsserts.assertEvent(events.single(OperativeEvent.class), DcisChange.UPDATED,
                JUDGE.profileId(), " Back to its player ",
                HistoryEntries.change(HistoryOwner.of(result), HistoryAction.OWNER_ASSIGNED));
        assertThat(event.operative()).isEqualTo(result);
        assertThat(event.operative().getOwner()).isEqualTo(handler.getId());
    }

    @Test
    void aRefusedAssignmentPublishesNoEvent() {
        when(operatives.findById(ownerless.getId())).thenReturn(Optional.of(ownerless));

        assertThatThrownBy(() -> service.assignOwner(FACTION, ownerless.getId(), handler.getId(), null, ORGA))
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

    /** The English texts of the history; {@code {0}} is the type of the data object. */
    private record HistoryTextPortStub(Map<String, String> bundle)
            implements de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort {
        @Override
        public String text(final String key, final Object... arguments) {
            return java.text.MessageFormat.format(bundle.get(key), arguments);
        }
    }
}
