/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.observability;

import io.micrometer.context.ThreadLocalAccessor;
import org.slf4j.MDC;

/**
 * Hands the log field {@code sessionId} over to worker threads (ADR-022). Registered through
 * {@code META-INF/services/io.micrometer.context.ThreadLocalAccessor}, so every
 * {@code ContextPropagatingTaskDecorator} and {@code ContextSnapshot} carries it next to the observation.
 */
public class SessionIdThreadLocalAccessor implements ThreadLocalAccessor<String> {
    /** Key of this accessor in the {@code ContextRegistry}. */
    public static final String CONTEXT_KEY = "torg.observability.sessionId";

    @Override
    public Object key() {
        return CONTEXT_KEY;
    }

    @Override
    public String getValue() {
        return MDC.get(SessionCorrelationFilter.MDC_KEY);
    }

    @Override
    public void setValue(final String value) {
        MDC.put(SessionCorrelationFilter.MDC_KEY, value);
    }

    @Override
    public void setValue() {
        MDC.remove(SessionCorrelationFilter.MDC_KEY);
    }
}
