/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;

import java.util.function.ToDoubleFunction;

/**
 * Registers the session gauges. No session id, customer id or other personal data is used as tag; the tag
 * {@code auth} is bounded to {@code free-tier}, {@code api-key} and {@code oidc}.
 */
public class ActiveSessionMetrics implements MeterBinder {

    public static final String ACTIVE = "torg.codex.sessions.active";
    public static final String ACTIVE_AUTH = "torg.codex.sessions.active.auth";

    private final ActiveSessionSource source;

    public ActiveSessionMetrics(final ActiveSessionSource source) {
        this.source = source;
    }

    @Override
    public void bindTo(final MeterRegistry registry) {
        Gauge.builder(ACTIVE, source, s -> s.counts().total())
                .description("Active HTTP sessions (within their timeout)").register(registry);
        auth(registry, "free-tier", SessionCounts::freeTier);
        auth(registry, "api-key", SessionCounts::apiKey);
        auth(registry, "oidc", SessionCounts::oidc);
    }

    private void auth(final MeterRegistry registry, final String kind, final ToDoubleFunction<SessionCounts> count) {
        Gauge.builder(ACTIVE_AUTH, source, s -> count.applyAsDouble(s.counts()))
                .description("Active HTTP sessions by sign-in kind; a session with both sign-ins counts in both")
                .tag("auth", kind).register(registry);
    }
}
