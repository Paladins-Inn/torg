/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.CampaignQuery;
import de.paladinsinn.torg.dcis.application.port.in.CampaignRepeatCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CampaignObjectsPort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.CampaignEvent;
import de.paladinsinn.torg.dcis.domain.event.CampaignObjectsRepeated;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.DebriefEvent;
import de.paladinsinn.torg.dcis.domain.event.DecisionPointEvent;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.domain.event.NoteToOperativesEvent;
import de.paladinsinn.torg.dcis.domain.event.ReportEvent;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.stream.Stream;

/**
 * Sends the present state of the campaign and of all data objects with a Core Earth Date again (ADR-062). The events carry
 * no actor and no history entry: a repetition is no change.
 *
 * @author klenkes74
 * @since 4.4.0
 */
@Slf4j
@RequiredArgsConstructor
public class CampaignRepeatService implements CampaignRepeatCommand {
    private static final String ADMIN = "ADMIN";
    private static final EventHistory NONE = EventHistory.of(null, null);

    @NonNull
    private final CampaignQuery campaigns;
    @NonNull
    private final CampaignObjectsPort objects;
    @NonNull
    private final DcisEventPort events;

    @Override
    public int repeatAll(final OperativeCaller caller) {
        if (!caller.roles().contains(ADMIN)) {
            log.info("Repetition of the campaign objects denied: the caller is no admin. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        // A receiver may need the mission of a briefing, the briefing of a debrief, and the note of a report.
        List<HistoryEvent> repeated = Stream.of(
                campaigns.current().stream().map(it -> new CampaignEvent(DcisChange.UPDATED, it, NONE)),
                objects.missions().stream().map(it -> new MissionEvent(DcisChange.UPDATED, it, NONE)),
                objects.briefings().stream().map(it -> new BriefingEvent(DcisChange.UPDATED, it, NONE)),
                objects.debriefs().stream().map(it -> new DebriefEvent(DcisChange.UPDATED, it, NONE)),
                objects.notes().stream().map(it -> new NoteToOperativesEvent(DcisChange.UPDATED, it, NONE)),
                objects.reports().stream().map(it -> new ReportEvent(DcisChange.UPDATED, it, NONE)),
                objects.decisionPoints().stream().map(it -> new DecisionPointEvent(DcisChange.UPDATED, it, NONE)))
                .<HistoryEvent>flatMap(found -> found).toList();
        repeated.forEach(events::publish);
        events.publish(new CampaignObjectsRepeated(repeated.size(), caller.profileId()));
        log.info("Campaign and its data objects are sent again. objects={}, caller={}", repeated.size(), caller.logId());
        return repeated.size();
    }
}
