/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.MissionPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ADMIN_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ANONYMOUS;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CATALOG;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.EARLIER;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.JUDGE;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ORGA_ID;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Only {@code ORGA} and {@code ADMIN} delete missions (decision of 2026-12-24): the delete is a soft delete with the
 * history entry {@code Deleted mission}. {@code JUDGE} and every other caller are refused, and nothing is stored.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MissionDeleteRefusalTest {
    @Mock
    private MissionPersistencePort persistence;
    @Mock
    private HistoryPersistencePort historyPersistence;
    @Mock
    private OperativePortraitPort images;
    @Mock
    private ImageReferencePort references;

    private MissionService service;

    @BeforeEach
    void setUp() {
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        service = new MissionService(persistence, CATALOG, new MissionPolicy(),
                ServiceFixtures.events(historyPersistence), CLOCK, new TitleImages(images, references), () -> Campaign.START);
    }

    private static Mission stored() {
        return Mission.builder().id(UUID.randomUUID()).version(2).name("SYN Mission").description("Synthetic.")
                .successCriteria("SYN success").goodSuccessCriteria("SYN good").outstandingSuccessCriteria("SYN best")
                .start(EARLIER).created(EARLIER).modified(EARLIER).published(true).faction(ALPHA).build();
    }

    @Test
    void orgaAndAdminDeleteTheMissionSoftlyAndWriteTheEntry() {
        Map<OperativeCaller, UUID> creators = Map.of(ORGA, ORGA_ID, ADMIN, ADMIN_ID);
        for (Map.Entry<OperativeCaller, UUID> manager : creators.entrySet()) {
            Mission mission = stored();
            when(persistence.findById(mission.getId())).thenReturn(Optional.of(mission));

            service.delete(ALPHA, mission.getId(), manager.getKey());

            ArgumentCaptor<Mission> saved = ArgumentCaptor.forClass(Mission.class);
            ArgumentCaptor<HistoryEntry> entry = ArgumentCaptor.forClass(HistoryEntry.class);
            verify(persistence).save(saved.capture());
            verify(historyPersistence).append(entry.capture());
            assertThat(saved.getValue().getId()).isEqualTo(mission.getId());
            assertThat(saved.getValue().getDeleted()).as("deleted at the time of the clock (UTC)").isEqualTo(NOW);
            assertThat(saved.getValue().getDeleted().getOffset()).isEqualTo(ZoneOffset.UTC);
            assertThat(entry.getValue().getData()).isEqualTo("Deleted mission");
            assertThat(entry.getValue().getOwnerId()).isEqualTo(mission.getId());
            assertThat(entry.getValue().getCreator()).isEqualTo(manager.getValue());
            clearInvocations(persistence, historyPersistence);
        }
    }

    @Test
    void judgeAndEveryOtherRoleAreRefusedAndNothingIsStoredOrWritten() {
        Mission mission = stored();
        when(persistence.findById(mission.getId())).thenReturn(Optional.of(mission));

        for (OperativeCaller caller : List.of(JUDGE, COMMANDER, PLAYER_A, ANONYMOUS)) {
            assertThat(MissionVisibility.canDelete(caller)).as("role of %s", caller.logId()).isFalse();
            assertThatThrownBy(() -> service.delete(ALPHA, mission.getId(), caller))
                    .as("role of %s", caller.logId())
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }

        verify(persistence, never()).save(any());
        verifyNoInteractions(historyPersistence);
    }

    @Test
    void aMissingForeignOrDeletedMissionIsLeftAlone() {
        Mission deleted = stored().delete(CLOCK);
        Mission alpha = stored();
        UUID missing = UUID.randomUUID();
        when(persistence.findById(deleted.getId())).thenReturn(Optional.of(deleted));
        when(persistence.findById(alpha.getId())).thenReturn(Optional.of(alpha));
        when(persistence.findById(missing)).thenReturn(Optional.empty());

        service.delete(ALPHA, deleted.getId(), ORGA);
        service.delete(ALPHA, missing, ADMIN);
        // a request that names another faction does not reach the mission
        service.delete(BETA, alpha.getId(), ADMIN);

        verify(persistence, never()).save(any());
        assertThat(MissionVisibility.canDelete(ORGA)).isTrue();
        assertThat(MissionVisibility.canDelete(ADMIN)).isTrue();
    }
}
