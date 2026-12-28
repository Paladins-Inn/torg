/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand.PurgedProfile;
import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand.ReleasedReferences;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.ProfileReferencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.DcisEvent;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The DCIS data of a user profile before its purge (ADR-064): its operatives, deleted ones included, are pseudonymized
 * and lose their owner (ADR-041), and every other reference is released (ADR-053). All data is synthetic.
 */
class ProfilePurgeServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-27T03:30:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    private static final ReleasedReferences RELEASED = new ReleasedReferences(4, 2, 3, 1, 1);

    private final OperativePersistencePort operatives = mock(OperativePersistencePort.class);
    private final OperativePortraitPort portraits = mock(OperativePortraitPort.class);
    private final ImageReferencePort imageReferences = mock(ImageReferencePort.class);
    private final ProfileReferencePort references = mock(ProfileReferencePort.class);
    private final List<DcisEvent> events = new ArrayList<>();
    private final ProfilePurgeService service = new ProfilePurgeService(operatives,
            new TitleImages(portraits, imageReferences), events::add, references, CLOCK);

    @Test
    void theOperativesOfTheProfileArePseudonymizedAndTheOtherReferencesReleased() {
        UUID uploaded = UUID.randomUUID();
        Operative active = Operative.builder().id(UUID.randomUUID()).version(1).faction("syn-alpha").owner(PROFILE)
                .name("Syn Active").description("Synthetic description").portraitUrl("/images/" + uploaded).build();
        Operative retired = Operative.builder().id(UUID.randomUUID()).version(3).faction("syn-alpha").owner(PROFILE)
                .name("Syn Retired").deleted(OffsetDateTime.parse("2026-01-01T00:00:00Z")).build();
        // Deleted before its owner closed the account: it still has the owner (ADR-041).
        Operative deleted = active.toBuilder().id(UUID.randomUUID()).build()
                .pseudonymize(Clock.offset(CLOCK, java.time.Duration.ofDays(-30)));
        when(operatives.findByOwner(PROFILE)).thenReturn(List.of(active, retired, deleted));
        when(operatives.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(references.release(PROFILE, HistoryEntry.PSEUDONYMIZED_DATA, OffsetDateTime.now(CLOCK)))
                .thenReturn(RELEASED);

        PurgedProfile result = service.pseudonymizeForPurge(PROFILE);

        assertThat(result).isEqualTo(new PurgedProfile(3, RELEASED));
        assertThat(events).hasSize(3).allSatisfy(event -> {
            OperativeEvent changed = (OperativeEvent) event;
            assertThat(changed.change()).isEqualTo(DcisChange.UPDATED);
            assertThat(changed.operative().getOwner()).isNull();
            assertThat(changed.operative().isFrozen()).isTrue();
            assertThat(changed.operative().getDescription()).isNull();
            assertThat(changed.operative().getPortraitUrl()).isNull();
            assertThat(changed.history().actor()).as("the system acts").isNull();
            assertThat(changed.history().entries()).singleElement().satisfies(entry -> {
                assertThat(entry.ownerType()).isEqualTo(HistoryOwnerType.OPERATIVE);
                assertThat(entry.textKey()).isEqualTo("history.default.deleted");
            });
        });
        assertThat(((OperativeEvent) events.get(1)).operative().getDeleted())
                .as("a retired operative keeps its retirement").isEqualTo(retired.getDeleted());
        assertThat(((OperativeEvent) events.get(2)).operative().getDeleted())
                .as("a deleted operative keeps the time of its deletion").isEqualTo(deleted.getDeleted());
        verify(portraits).delete("/images/" + uploaded, PROFILE);
    }

    @Test
    void aProfileWithoutOperativesOnlyReleasesItsReferences() {
        when(operatives.findByOwner(PROFILE)).thenReturn(List.of());
        when(references.release(any(), any(), any())).thenReturn(new ReleasedReferences(0, 0, 0, 0, 0));

        assertThat(service.pseudonymizeForPurge(PROFILE).operatives()).isZero();

        assertThat(events).isEmpty();
        verify(operatives, never()).save(any());
        verify(references).release(PROFILE, HistoryEntry.PSEUDONYMIZED_DATA, OffsetDateTime.now(CLOCK));
    }

    @Test
    void everyCollaboratorIsRequired() {
        TitleImages images = new TitleImages(portraits, imageReferences);
        assertThatNullPointerException().isThrownBy(
                () -> new ProfilePurgeService(null, images, events::add, references, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new ProfilePurgeService(operatives, null, events::add, references, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new ProfilePurgeService(operatives, images, null, references, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new ProfilePurgeService(operatives, images, events::add, null, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new ProfilePurgeService(operatives, images, events::add, references, null));
    }
}
