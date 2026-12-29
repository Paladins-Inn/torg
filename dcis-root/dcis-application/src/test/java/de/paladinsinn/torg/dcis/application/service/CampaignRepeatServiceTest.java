/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.out.CampaignObjectsPort;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.CampaignEvent;
import de.paladinsinn.torg.dcis.domain.event.CampaignObjectsRepeated;
import de.paladinsinn.torg.dcis.domain.event.DebriefEvent;
import de.paladinsinn.torg.dcis.domain.event.DecisionPointEvent;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.domain.event.NoteToOperativesEvent;
import de.paladinsinn.torg.dcis.domain.event.ReportEvent;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The repetition of the campaign and its data objects (ADR-062): the order, no history, and only for an admin. */
class CampaignRepeatServiceTest {
    private final CampaignQuery campaigns = mock(CampaignQuery.class);
    private final CampaignObjectsPort objects = mock(CampaignObjectsPort.class);
    private final ArbitrationFixtures.RecordingEvents events = new ArbitrationFixtures.RecordingEvents();
    private final CampaignRepeatService service = new CampaignRepeatService(campaigns, objects, events);

    @Test
    void anAdminSendsEveryObjectAgainWithoutHistory() {
        when(campaigns.current()).thenReturn(Optional.of(Campaign.builder().slug("syn").build()));
        when(objects.missions()).thenReturn(List.of(Mission.builder().build()));
        when(objects.briefings()).thenReturn(List.of(Briefing.builder().build()));
        when(objects.debriefs()).thenReturn(List.of(Debrief.builder().build()));
        when(objects.notes()).thenReturn(List.of(NoteToOperatives.builder().build()));
        when(objects.reports()).thenReturn(List.of(Report.builder().build()));
        when(objects.decisionPoints()).thenReturn(List.of(DecisionPoint.builder().build()));

        assertThat(service.repeatAll(ServiceFixtures.ADMIN)).isEqualTo(7);

        assertThat(events.history).hasExactlyElementsOfTypes(CampaignEvent.class, MissionEvent.class,
                BriefingEvent.class, DebriefEvent.class, NoteToOperativesEvent.class, ReportEvent.class,
                DecisionPointEvent.class).allSatisfy(event -> {
            assertThat(event.history().actor()).isNull();
            assertThat(event.history().entries()).isEmpty();
        });
        assertThat(events.published).containsExactly(new CampaignObjectsRepeated(7, ServiceFixtures.ADMIN_ID));
    }

    @Test
    void nobodyElseSendsAnything() {
        for (var caller : List.of(ServiceFixtures.ORGA, ServiceFixtures.JUDGE, ServiceFixtures.ANONYMOUS)) {
            assertThatThrownBy(() -> service.repeatAll(caller)).isInstanceOf(OperativeAccessDeniedException.class);
        }
        assertThat(events.all).isEmpty();
    }

    @Test
    void requiresAllCollaborators() {
        assertThatNullPointerException().isThrownBy(() -> new CampaignRepeatService(null, objects, events));
        assertThatNullPointerException().isThrownBy(() -> new CampaignRepeatService(campaigns, null, events));
        assertThatNullPointerException().isThrownBy(() -> new CampaignRepeatService(campaigns, objects, null));
    }
}
