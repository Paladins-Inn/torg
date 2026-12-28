/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceFilter;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentEvidencePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentHoldChanged;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * The evidences of the consents to the naming of operatives in Core Earth News (ADR-041): admins read them and hold
 * their deletion, the purge of a user profile starts their retention, and a daily job deletes them afterwards. The log
 * names an evidence by its id only.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class NewsConsentEvidenceService implements NewsConsentEvidenceQuery, NewsConsentEvidenceCommand {
    @NonNull
    private final NewsConsentEvidencePersistencePort evidences;
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public Page<NewsConsentEvidence> find(final NewsConsentEvidenceFilter filter, final PageRequest request,
                                          final OperativeCaller caller) {
        requireAdmin(caller, filter.operative());
        Page<NewsConsentEvidence> result = evidences.find(filter, request);
        log.info("Evidences of news consents read. caller={}, count={}", caller.logId(), result.content().size());
        return result;
    }

    @Override
    public void setHold(final UUID id, final boolean held, final OperativeCaller caller) {
        requireAdmin(caller, null);
        if (!evidences.setHold(id, held ? OffsetDateTime.now(clock) : null)) {
            if (!evidences.exists(id)) {
                log.info("Hold of an evidence not changed: not found. evidence={}", id);
                throw new NewsConsentEvidenceNotFoundException(id);
            }
            return;
        }
        events.publish(new NewsConsentHoldChanged(id, held, caller.profileId()));
        log.info("Hold of an evidence changed. evidence={}, held={}, caller={}", id, held, caller.logId());
    }

    @Override
    public int startRetention(final UUID profile) {
        Instant now = clock.instant();
        OffsetDateTime end = NewsConsentEvidence.endOfRetention(now);
        int count = evidences.startRetention(profile, now.atOffset(ZoneOffset.UTC), end);
        log.info("Retention of the evidences of a deleted user profile started. profile={}, evidences={}, end={}",
                profile, count, end);
        return count;
    }

    @Override
    public List<UUID> findDue() {
        return evidences.findDue(OffsetDateTime.now(clock));
    }

    @Override
    public boolean deleteDue(final UUID id) {
        boolean deleted = evidences.deleteDue(id, OffsetDateTime.now(clock));
        log.info("Evidence of a news consent after its retention. evidence={}, deleted={}", id, deleted);
        return deleted;
    }

    private static void requireAdmin(final OperativeCaller caller, final UUID operative) {
        if (!OperativeVisibility.canSeeNewsConsentEvidence(caller)) {
            log.info("Evidences of news consents denied: the caller is no admin. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), operative);
        }
    }
}
