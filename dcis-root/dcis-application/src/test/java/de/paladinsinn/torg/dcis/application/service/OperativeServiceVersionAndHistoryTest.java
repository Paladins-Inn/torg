/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeProfilePolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The version of an operative in its use cases (optimistic locking, to-do 37) and the manual history entries of a
 * frozen operative (ADR-041). All data is synthetic.
 */
@ExtendWith(MockitoExtension.class)
class OperativeServiceVersionAndHistoryTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T08:00:00Z"), ZoneOffset.UTC);
    private static final String FACTION = "syn-alpha";
    private static final UUID OWNER_ID = UUID.fromString("00000000-0000-4000-8000-0000000000d1");
    private static final OperativeCaller OWNER = new OperativeCaller("syn-owner", Set.of("HANDLER"), OWNER_ID);
    private static final OperativeCaller ORGA = new OperativeCaller("syn-orga", Set.of("ORGA"),
            UUID.fromString("00000000-0000-4000-8000-0000000000d2"));
    private static final OperativeCaller JUDGE = new OperativeCaller("syn-judge", Set.of("JUDGE"),
            UUID.fromString("00000000-0000-4000-8000-0000000000d3"));
    private static final OperativeCaller ADMIN = new OperativeCaller("syn-admin", Set.of("ADMIN"),
            UUID.fromString("00000000-0000-4000-8000-0000000000d4"));
    private static final OperativeCaller WITHOUT_ROLES = new OperativeCaller("syn-nobody", Set.of(),
            UUID.fromString("00000000-0000-4000-8000-0000000000d5"));

    private static final CatalogReferencePort CATALOG = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of(FACTION);
        }

        @Override
        public List<String> cosms() {
            return List.of(Operative.CORE_EARTH);
        }
    };

    @Mock
    private OperativePersistencePort persistence;
    @Mock
    private OperativePortraitPort portraits;
    @Mock
    private ImageReferencePort references;
    @Mock
    private HistoryPersistencePort historyPersistence;

    private OperativeService service;
    private Operative stored;

    @BeforeEach
    void setUp() {
        HistoryTextPort texts = (key, arguments) -> key + (arguments.length == 0 ? "" : " " + arguments[0]);
        HistoryService history = new HistoryService(historyPersistence, texts, CLOCK);
        service = new OperativeService(persistence, CATALOG, new TitleImages(portraits, references),
                new OperativeNamingPolicy(), new OperativeProfilePolicy(), history,
                new ArbitrationFixtures.RecordingEvents(
                        new HistoryRecorder(historyPersistence, historyPersistence::append, texts, CLOCK)), CLOCK);
        stored = Operative.newFor(FACTION, OWNER_ID, CLOCK).toBuilder().name("Syn Runner").version(3).build();
    }

    @Test
    void aFormOfAnOlderVersionIsRefused() {
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        Operative older = stored.toBuilder().name("Syn Renamed").version(2).build();

        for (OperativeCaller caller : new OperativeCaller[] {OWNER, ORGA}) {
            assertThatThrownBy(() -> service.save(FACTION, older, null, caller))
                    .isInstanceOfSatisfying(ConcurrentChangeException.class, changed -> {
                        assertThat(changed.getType()).isEqualTo(HistoryOwnerType.OPERATIVE);
                        assertThat(changed.getId()).isEqualTo(stored.getId());
                    });
        }
        verify(persistence, never()).save(any(Operative.class));
    }

    @Test
    void theStoredVersionGoesToThePersistenceForPlayersAndPrivilegedCallers() {
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any(Operative.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // The form of the current version, and a request without version (REST API), are compared with the state
        // the use case reads; the persistence compares that version again when it saves.
        Operative current = stored.toBuilder().name("Syn Renamed").build();
        Operative withoutVersion = stored.toBuilder().name("Syn Again").version(null).build();
        assertThat(service.save(FACTION, current, null, OWNER).getVersion()).isEqualTo(3);
        assertThat(service.save(FACTION, withoutVersion, null, ORGA).getVersion()).isEqualTo(3);
        assertThat(service.save(FACTION, withoutVersion, null, OWNER).getVersion()).isEqualTo(3);
    }

    @Test
    void aNewOperativeStartsWithoutVersion() {
        Operative fresh = Operative.newFor(FACTION, OWNER_ID, CLOCK).toBuilder().name("Syn Fresh").version(9).build();
        when(persistence.findById(fresh.getId())).thenReturn(Optional.empty());
        when(persistence.save(any(Operative.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.save(FACTION, fresh, null, OWNER).getVersion()).isNull();
        assertThat(service.save(FACTION, fresh, null, ORGA).getVersion()).isNull();
    }

    @Test
    void theOtherCommandsHandTheStoredVersionToThePersistence() {
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(persistence.save(any(Operative.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.retire(FACTION, stored.getId(), OWNER).getVersion()).isEqualTo(3);
        ArgumentCaptor<Operative> saved = ArgumentCaptor.forClass(Operative.class);
        verify(persistence).save(saved.capture());
        assertThat(saved.getValue().getVersion()).isEqualTo(3);
    }

    @Test
    void adminsJudgesAndOrgaAddManualEntriesToAFrozenOperative() {
        Operative frozen = stored.pseudonymize(CLOCK);
        when(persistence.findById(frozen.getId())).thenReturn(Optional.of(frozen));
        when(historyPersistence.append(any(HistoryEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        for (OperativeCaller caller : new OperativeCaller[] {ADMIN, JUDGE, ORGA}) {
            HistoryEntry entry = service.addHistory(frozen, HistoryType.SECRET, "Syn note", caller);

            assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.OPERATIVE);
            assertThat(entry.getOwnerId()).isEqualTo(frozen.getId());
            assertThat(entry.getCreator()).isEqualTo(caller.profileId());
            assertThat(entry.getData()).isEqualTo("Syn note");
        }
    }

    @Test
    void handlersAddNoManualEntriesToAFrozenOperative() {
        Operative frozen = stored.pseudonymize(CLOCK);
        when(persistence.findById(frozen.getId())).thenReturn(Optional.of(frozen));

        // The owner is no exception: a frozen operative takes entries of ADMIN, JUDGE, and ORGA only (ADR-041).
        assertThatThrownBy(() -> service.addHistory(frozen, HistoryType.PUBLIC, "Syn note", OWNER))
                .isInstanceOf(OperativePseudonymizedException.class);
        // Without any manual type the history refuses the entry, whatever the state is (ADR-053).
        assertThatThrownBy(() -> service.addHistory(frozen, HistoryType.PUBLIC, "Syn note", WITHOUT_ROLES))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(historyPersistence, never()).append(any(HistoryEntry.class));
    }

    @Test
    void theStoredStateDecidesAndAnActiveOperativeTakesEntriesOfHandlers() {
        // The submitted operative looks frozen, the stored one is active again: the stored state counts.
        Operative reactivated = stored.pseudonymize(CLOCK).reactivate(CLOCK);
        when(persistence.findById(reactivated.getId())).thenReturn(Optional.of(reactivated));
        when(historyPersistence.append(any(HistoryEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        HistoryEntry entry = service.addHistory(stored.pseudonymize(CLOCK), HistoryType.PUBLIC, "Syn note", OWNER);

        assertThat(entry.getData()).isEqualTo("Syn note");
    }

    @Test
    void aMissingOperativeTakesNoEntry() {
        when(persistence.findById(stored.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addHistory(stored, HistoryType.PUBLIC, "Syn note", ORGA))
                .isInstanceOf(OperativeNotFoundException.class);
    }

    /** A deletion that ran at the same moment (ADR-053): what it erased never comes back with a late entry. */
    @Test
    void anEntryAfterADeletionAtTheSameMomentIsRefusedWhereItsTextWouldHaveBeenErased() {
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(historyPersistence.lockErasedOperative(stored.getId(), 3)).thenReturn(true);
        OperativeCaller owningAdmin = new OperativeCaller("syn-owner", Set.of("ADMIN"), OWNER_ID);
        OperativeCaller otherHandler = new OperativeCaller("syn-handler", Set.of("HANDLER"),
                UUID.fromString("00000000-0000-4000-8000-0000000000d6"));

        for (OperativeCaller caller : new OperativeCaller[] {OWNER, owningAdmin, otherHandler}) {
            assertThatThrownBy(() -> service.addHistory(stored, HistoryType.PUBLIC, "Syn note", caller))
                    .isInstanceOf(OperativePseudonymizedException.class);
        }
        verify(historyPersistence, never()).append(any(HistoryEntry.class));

        when(historyPersistence.append(any(HistoryEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));
        assertThat(service.addHistory(stored, HistoryType.PUBLIC, "Syn note", ADMIN).getData())
                .as("an admin adds entries to a deleted operative too").isEqualTo("Syn note");
    }

    @Test
    void anEntryLocksTheProfileOfItsCreatorBeforeTheOperativeAndAPurgedProfileAddsNone() {
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        when(historyPersistence.append(any(HistoryEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.addHistory(stored, HistoryType.PUBLIC, "Syn note", OWNER);

        InOrder order = inOrder(historyPersistence);
        order.verify(historyPersistence).lockProfiles(Set.of(OWNER_ID));
        order.verify(historyPersistence).lockErasedOperative(stored.getId(), 3);
        order.verify(historyPersistence).append(any(HistoryEntry.class));

        when(historyPersistence.lockProfiles(Set.of(OWNER_ID))).thenReturn(Set.of(OWNER_ID));
        assertThatThrownBy(() -> service.addHistory(stored, HistoryType.PUBLIC, "Syn note", OWNER))
                .isInstanceOf(OperativePseudonymizedException.class);
    }

    @Test
    void aCallerWithoutAUserProfileIsStillDenied() {
        when(persistence.findById(stored.getId())).thenReturn(Optional.of(stored));
        OperativeCaller nameless = new OperativeCaller("syn-orga", Set.of("ORGA"));

        assertThatThrownBy(() -> service.addHistory(stored, HistoryType.PRIVATE, "Syn note", nameless))
                .isInstanceOf(OperativeAccessDeniedException.class);
        verify(historyPersistence, never()).lockProfiles(any());
    }
}
