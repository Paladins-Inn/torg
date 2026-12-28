/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentEvidencePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentRepeatPort;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentChange;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentRepetition;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Follows every change of a consent to the naming of an operative in Core Earth News (ADR-041): it stores the end in
 * the evidence and plans the repetitions of the event. The adapter of the module {@code dcis} calls it synchronously
 * for each event of an operative, in the transaction of the use case. If it fails, the change does not take place.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class NewsConsentRecorder {
    @NonNull
    private final NewsConsentEvidencePersistencePort evidences;
    @NonNull
    private final NewsConsentRepeatPort repeats;
    @NonNull
    private final NewsConsentRepetition repetition;
    @NonNull
    private final Clock clock;

    /**
     * @param event the event of an operative; without a change of the consent, nothing happens.
     * @throws LegalEntryNotWrittenException if the evidence or the repetitions cannot be stored.
     */
    public void record(final OperativeEvent event) {
        NewsConsentChange change = event.newsConsent();
        if (change == null) {
            return;
        }
        UUID operative = event.operative().getId();
        Instant now = clock.instant();
        try {
            if (change.isEnd() && evidences.end(operative, now.atOffset(ZoneOffset.UTC)) == 0) {
                // The end of a consent never depends on it: the handler has to get rid of the consent.
                log.warn("The ended consent had no open evidence. operative={}", operative);
            }
            repeats.plan(operative, now, repetition.first(now));
        } catch (RuntimeException failure) {
            throw new LegalEntryNotWrittenException(HistoryOwnerType.OPERATIVE, operative, failure);
        }
        log.info("Consent to the naming in Core Earth News changed. operative={}, change={}", operative, change);
    }
}
