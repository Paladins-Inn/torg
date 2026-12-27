/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Matches if the events use the broker (ADR-003): {@code torg.events.enabled=true}, or the property is not set and the
 * profile {@code messaging} is active. A native build fixes the decision at build time (ADR-051).
 */
public class BrokerEventsCondition implements Condition {

    /**
     * Decides whether the broker is used.
     *
     * @param environment the environment
     * @return {@code true} if the events use the broker
     */
    public static boolean brokerEnabled(final Environment environment) {
        Boolean enabled = environment.getProperty(TorgEventsProperties.PREFIX + ".enabled", Boolean.class);
        return enabled != null ? enabled : environment.matchesProfiles(TorgEventsProperties.PROFILE);
    }

    @Override
    public boolean matches(final ConditionContext context, final AnnotatedTypeMetadata metadata) {
        return brokerEnabled(context.getEnvironment());
    }

    /** Matches if the events stay local: the negation of {@link BrokerEventsCondition}. */
    public static class Local implements Condition {
        @Override
        public boolean matches(final ConditionContext context, final AnnotatedTypeMetadata metadata) {
            return !brokerEnabled(context.getEnvironment());
        }
    }
}
