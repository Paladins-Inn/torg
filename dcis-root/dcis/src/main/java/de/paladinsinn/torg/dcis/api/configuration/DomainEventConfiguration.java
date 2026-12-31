/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.events.api.EventSender;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import de.paladinsinn.torg.core.persistence.history.Revisions;
import de.paladinsinn.torg.dcis.api.events.ActionToastListener;
import de.paladinsinn.torg.dcis.api.events.CloudEventPublisher;
import de.paladinsinn.torg.dcis.api.events.HistoryEventListener;
import de.paladinsinn.torg.dcis.api.profiles.SharedProfileHistoryAdapter;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ProfileHistoryPort;
import de.paladinsinn.torg.dcis.application.service.HistoryRecorder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wiring of the listeners of the domain events with history (ADR-003, ADR-053): the central history recorder, whose
 * entries follow the commit of the use case ({@link HistoryWriter}; the legal ones join its transaction), and the publisher
 * of the events of the event catalogue, which {@code torg-events} sends after the commit.
 */
@Configuration(proxyBeanMethods = false)
public class DomainEventConfiguration {
    /**
     * @param history the history of the shared profiles of {@code torg-security}.
     * @return the port of the history entries of the user profiles (ADR-064).
     */
    @Bean
    public ProfileHistoryPort profileHistoryPort(final ProfileHistoryPersistencePort history) {
        return new SharedProfileHistoryAdapter(history);
    }

    /**
     * @param history   the persistence of the history entries of the DCIS.
     * @param profiles  the history of the user profiles.
     * @param dcisClock the clock.
     * @return the central writer of the history entries.
     */
    @Bean
    public HistoryRecorder historyRecorder(
            final HistoryPersistencePort history, final ProfileHistoryPort profiles, final Clock dcisClock) {
        return new HistoryRecorder(history, profiles, new EnglishHistoryTextAdapter(), dcisClock);
    }

    /**
     * @param recorder  the central writer of the history entries.
     * @param writer    writes entries after the commit of the use case (ADR-053, ADR-064).
     * @param revisions the revisions of the change log (ADR-066).
     * @return the synchronous listener that writes the history of every domain event.
     */
    @Bean
    public HistoryEventListener historyEventListener(final HistoryRecorder recorder, final HistoryWriter writer,
                                                     final ObjectProvider<Revisions> revisions) {
        return new HistoryEventListener(recorder, writer, () -> revisions.getObject().reserved());
    }

    /**
     * @param publisher the publisher of the Spring events.
     * @param senders   the sender of {@code torg-events} for the changes that a received event causes (ADR-043).
     * @return the listener that publishes the events of the event catalogue.
     */
    @Bean
    public CloudEventPublisher cloudEventPublisher(final ApplicationEventPublisher publisher,
                                                   final ObjectProvider<EventSender> senders) {
        EventSender sender = senders.getIfAvailable();
        return sender == null ? new CloudEventPublisher(publisher) : new CloudEventPublisher(publisher, sender);
    }

    /**
     * @param publisher the publisher of the Spring events.
     * @return the listener that turns the domain events into toasts for the user who acted (ADR-024).
     */
    @Bean
    public ActionToastListener actionToastListener(final ApplicationEventPublisher publisher) {
        return new ActionToastListener(publisher);
    }
}
