/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import de.paladinsinn.torg.dcis.api.events.cloud.DcisCloudEvents;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;

/**
 * Publishes the domain events of the published areas and the events of the shared user profiles of
 * {@code torg-security} as the events of the event catalogue (ADR-003): it maps each event with {@link DcisCloudEvents}
 * and publishes the result as a Spring event. {@code torg-events} sends it to
 * the broker after the commit of the use case and drops it on a rollback; without the broker it stays local.
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Slf4j
@RequiredArgsConstructor
public class CloudEventPublisher {
    @NonNull
    private final ApplicationEventPublisher publisher;

    /**
     * @param event the domain event of a use case.
     */
    @EventListener
    public void on(final HistoryEvent event) {
        DcisCloudEvents.of(event).ifPresent(published -> {
            log.debug("Publishing event of the catalogue. type={}", published.getClass().getSimpleName());
            publisher.publishEvent(published);
        });
    }

    /**
     * @param event the event of a shared user profile of {@code torg-security} (ADR-064).
     */
    @EventListener
    public void onUserProfile(final UserProfileEvent event) {
        DcisCloudEvents.of(event).ifPresent(published -> {
            log.debug("Publishing event of the catalogue. type={}", published.getClass().getSimpleName());
            publisher.publishEvent(published);
        });
    }
}
