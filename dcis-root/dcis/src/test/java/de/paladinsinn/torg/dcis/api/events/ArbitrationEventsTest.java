/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.dcis.api.configuration.ArbitrationConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationAssignmentCommand;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationCreated;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeNeeded;
import de.paladinsinn.torg.dcis.domain.event.JudgeRoleLost;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The adapter of the domain events (ADR-060): it publishes them as Spring events, and its listener calls the automatic
 * judge assignment synchronously, in the thread of the publisher.
 */
class ArbitrationEventsTest {
    private static final UUID ARBITRATION = UUID.fromString("00000000-0000-4000-8000-0000000000e1");
    private static final UUID JUDGE = UUID.fromString("00000000-0000-4000-8000-0000000000e2");

    @Test
    void theAdapterHandsTheEventToSpring() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        ArbitrationCreated event = new ArbitrationCreated(ARBITRATION);

        new SpringDcisEventAdapter(publisher).publish(event);

        verify(publisher).publishEvent(event);
        assertThatNullPointerException().isThrownBy(() -> new SpringDcisEventAdapter(null));
        assertThatNullPointerException().isThrownBy(() -> new ArbitrationEventListener(null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void theListenerAssignsAJudgeAndReleasesAFormerJudge() {
        ArbitrationAssignmentCommand assignment = mock(ArbitrationAssignmentCommand.class);
        ObjectProvider<ArbitrationAssignmentCommand> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(assignment);
        ArbitrationEventListener listener = new ArbitrationEventListener(provider);

        listener.onJudgeNeeded(new ArbitrationJudgeNeeded(ARBITRATION, JUDGE));
        listener.onJudgeRoleLost(new JudgeRoleLost(JUDGE));

        verify(assignment).assignAutomatically(ARBITRATION, JUDGE);
        verify(assignment).releaseJudge(JUDGE);
    }

    @Test
    @SuppressWarnings("unchecked")
    void withoutTheArbitrationUseCasesTheEventsChangeNothing() {
        ObjectProvider<ArbitrationAssignmentCommand> provider = mock(ObjectProvider.class);
        ArbitrationEventListener listener = new ArbitrationEventListener(provider);

        listener.onJudgeNeeded(new ArbitrationJudgeNeeded(ARBITRATION, null));
        listener.onJudgeRoleLost(new JudgeRoleLost(JUDGE));

        verify(provider, times(2)).getIfAvailable();
    }

    @Test
    void springCallsTheListenerSynchronouslyInThePublishingThread() {
        ArbitrationAssignmentCommand assignment = mock(ArbitrationAssignmentCommand.class);
        Thread publishing = Thread.currentThread();
        Thread[] called = new Thread[1];
        when(assignment.releaseJudge(any())).thenAnswer(call -> {
            called[0] = Thread.currentThread();
            return 1;
        });
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(ArbitrationAssignmentCommand.class, () -> assignment);
            context.register(ArbitrationConfiguration.class);
            context.refresh();

            context.getBean(DcisEventPort.class)
                    .publish(new JudgeRoleLost(JUDGE));
            context.getBean(DcisEventPort.class)
                    .publish(new ArbitrationCreated(ARBITRATION));
        }

        verify(assignment).releaseJudge(JUDGE);
        assertThat(called[0]).isSameAs(publishing);
    }
}
