/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.observation.ObservationRegistry;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Test-only {@link ObservationHandler} that records every stopped observation context so tests can
 * assert the low-cardinality {@code outcome} tag and the sanitized error recorded by security code.
 */
final class SecurityObservationRecorder implements ObservationHandler<Observation.Context> {

    private final List<Observation.Context> stopped = new CopyOnWriteArrayList<>();
    private final ObservationRegistry registry = ObservationRegistry.create();

    SecurityObservationRecorder() {
        registry.observationConfig().observationHandler(this);
    }

    ObservationRegistry registry() {
        return registry;
    }

    @Override
    public boolean supportsContext(final Observation.Context context) {
        return true;
    }

    @Override
    public void onStop(final Observation.Context context) {
        stopped.add(context);
    }

    List<Observation.Context> stopped() {
        return List.copyOf(stopped);
    }

    Observation.Context last() {
        if (stopped.isEmpty()) {
            throw new AssertionError("No observation was stopped.");
        }
        return stopped.get(stopped.size() - 1);
    }

    String lastOutcome() {
        KeyValue outcome = last().getLowCardinalityKeyValue("outcome");
        return outcome == null ? null : outcome.getValue();
    }

    Throwable lastError() {
        return last().getError();
    }
}
