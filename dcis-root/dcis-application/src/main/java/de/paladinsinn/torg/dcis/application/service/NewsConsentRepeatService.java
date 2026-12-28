/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.NewsConsentRepeatCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentRepeatPort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentRepetitionPlanned;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentRepetition;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Sends the events of changed consents again (ADR-041). The event carries the state of the operative at the time of the
 * repetition and no history: a repetition is no change. An admin starts the repetition for all consents.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class NewsConsentRepeatService implements NewsConsentRepeatCommand {
    @NonNull
    private final NewsConsentRepeatPort repeats;
    @NonNull
    private final OperativePersistencePort operatives;
    @NonNull
    private final NewsConsentRepetition repetition;
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public List<UUID> findDue() {
        return repeats.findDue(clock.instant());
    }

    @Override
    public boolean repeat(final UUID operative) {
        Instant now = clock.instant();
        Optional<NewsConsentRepeatPort.Plan> plan = repeats.find(operative).filter(found -> !found.next().isAfter(now));
        if (plan.isEmpty() || !repeats.take(operative, plan.get().next(),
                repetition.next(plan.get().changed(), now).orElse(null))) {
            log.debug("No repetition of a news consent due. operative={}", operative);
            return false;
        }
        // Read after the plan is locked: a consent that changes now is sent by its own event with a higher version.
        Operative present = operatives.findById(operative).orElseThrow();
        events.publish(new OperativeEvent(DcisChange.UPDATED, present, EventHistory.of(null, null)));
        log.info("Event of a news consent sent again. operative={}, consent={}", operative, present.hasNewsConsent());
        return true;
    }

    @Override
    public int repeatAll(final OperativeCaller caller) {
        if (!OperativeVisibility.canSeeNewsConsentEvidence(caller)) {
            log.info("Repetition of the news consents denied: the caller is no admin. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        int count = repeats.planAll(clock.instant());
        events.publish(new NewsConsentRepetitionPlanned(count, caller.profileId()));
        log.info("Events of all news consents are sent again. operatives={}, caller={}", count, caller.logId());
        return count;
    }
}
