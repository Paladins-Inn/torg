/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.core.events.api.EventSender;
import de.paladinsinn.torg.core.events.publisher.RemoteEventScope;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import de.paladinsinn.torg.dcis.api.events.cloud.DcisCloudEvents;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Publishes the domain events of the published areas and the events of the shared user profiles of
 * {@code torg-security} as the events of the event catalogue (ADR-003): it maps each event with {@link DcisCloudEvents}
 * and publishes the result as a Spring event. {@code torg-events} sends it to
 * the broker after the commit of the use case and drops it on a rollback; without the broker it stays local.
 *
 * <p>A change that a received event causes, such as a faction taken over from the Torg Codex (ADR-043), happens inside
 * the {@link RemoteEventScope}, where {@code torg-events} forwards nothing. Such a change is handed to the
 * {@link EventSender} instead: after the commit inside a transaction, at once without one. Each change takes exactly one
 * of the two ways, so it is never sent twice.</p>
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Slf4j
public class CloudEventPublisher {
    private final ApplicationEventPublisher publisher;
    private final EventSender sender;

    /**
     * Without an {@link EventSender}, a change inside the {@link RemoteEventScope} is published as a local Spring event,
     * like the {@link EventSender} of {@code torg-events} without the broker.
     *
     * @param publisher the publisher of the Spring events.
     */
    public CloudEventPublisher(final ApplicationEventPublisher publisher) {
        this(publisher, publisher::publishEvent);
    }

    /**
     * @param publisher the publisher of the Spring events.
     * @param sender    sends the events of the changes that a received event causes.
     */
    public CloudEventPublisher(@NonNull final ApplicationEventPublisher publisher, @NonNull final EventSender sender) {
        this.publisher = publisher;
        this.sender = sender;
    }

    /**
     * @param event the domain event of a use case.
     */
    @EventListener
    public void on(final HistoryEvent event) {
        DcisCloudEvents.of(event).ifPresent(this::publish);
    }

    /**
     * @param event the event of a shared user profile of {@code torg-security} (ADR-064).
     */
    @EventListener
    public void onUserProfile(final UserProfileEvent event) {
        DcisCloudEvents.of(event).ifPresent(this::publish);
    }

    private void publish(final Object published) {
        if (!RemoteEventScope.isActive()) {
            log.debug("Publishing event of the catalogue. type={}", published.getClass().getSimpleName());
            publisher.publishEvent(published);
            return;
        }
        log.debug("Sending event of the catalogue caused by a received event. type={}",
                published.getClass().getSimpleName());
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new AfterCommitSend(sender, published));
        } else {
            sender.send(published);
        }
    }

    /**
     * Sends the event after the commit; a rollback drops it.
     *
     * @param sender the sender of {@code torg-events}.
     * @param event  the event of the catalogue.
     */
    private record AfterCommitSend(EventSender sender, Object event) implements TransactionSynchronization {
        @Override
        public void afterCommit() {
            sender.send(event);
        }
    }
}
