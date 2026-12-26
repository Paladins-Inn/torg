/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.api.events.ArbitrationEventListener;
import de.paladinsinn.torg.dcis.api.events.SpringDcisEventAdapter;
import de.paladinsinn.torg.dcis.api.events.UserProfileEventListener;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationAssignmentCommand;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring of the arbitrations (ADR-060): the publisher of the domain events and the listener of the judge assignment.
 * The use cases of the arbitrations join here together with their persistence adapter.
 */
@Configuration(proxyBeanMethods = false)
public class ArbitrationConfiguration {
    /**
     * @param publisher the publisher of the Spring events.
     * @return the publisher of the domain events of the DCIS; the listeners run in the transaction of the use case.
     */
    @Bean
    public DcisEventPort dcisEventPort(final ApplicationEventPublisher publisher) {
        return new SpringDcisEventAdapter(publisher);
    }

    /**
     * @param events the publisher of the domain events of the DCIS.
     * @return the listener that turns a lost role {@code judge} of a shared user profile into {@code JudgeRoleLost}
     *         (ADR-060, ADR-064).
     */
    @Bean
    public UserProfileEventListener userProfileEventListener(final DcisEventPort events) {
        return new UserProfileEventListener(events);
    }

    /**
     * @param assignment the automatic assignment of the preceding judge, once it is wired.
     * @return the listener of the events {@code ArbitrationJudgeNeeded} and {@code JudgeRoleLost}.
     */
    @Bean
    public ArbitrationEventListener arbitrationEventListener(
            final ObjectProvider<ArbitrationAssignmentCommand> assignment) {
        return new ArbitrationEventListener(assignment);
    }
}
