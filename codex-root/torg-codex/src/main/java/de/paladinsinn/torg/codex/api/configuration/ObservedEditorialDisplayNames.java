/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialDisplayNames;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Records the result of every display-name listing and change of both admin surfaces as one low-cardinality
 * Micrometer timer ({@value #METRIC}, tags {@code operation} and {@code outcome}) and one ECS log event, and translates
 * an unavailable authorization service into the shared {@link EditorialCatalogException.Reason#UNAVAILABLE} outcome.
 * Neither carries display names, editor UUIDs, issuers, subjects or credentials. Reading the signed-in editor for
 * the page header is not recorded.
 */
@Slf4j
@RequiredArgsConstructor
final class ObservedEditorialDisplayNames implements EditorialDisplayNames {
    /** Micrometer name of the display-name operation timer. */
    static final String METRIC = "torg.codex.editorial.editors";
    private final EditorialDisplayNames names;
    private final MeterRegistry meters;

    @Override
    public Editor current() {
        return names.current();
    }

    @Override
    public List<Editor> editors() {
        return observe("list-editors", names::editors);
    }

    @Override
    public Editor rename(UUID editor, String displayName) {
        return observe("rename-display-name", () -> names.rename(editor, displayName));
    }

    private <T> T observe(String operation, Supplier<T> call) {
        long started = System.nanoTime();
        String outcome = "error";
        try {
            T result = call.get();
            outcome = "success";
            return result;
        } catch (EditorialCatalogException failure) {
            outcome = failure.reason().name().toLowerCase(Locale.ROOT).replace('_', '-');
            throw failure;
        } catch (EditorialPermissionsPort.UnavailableException unavailable) {
            outcome = "unavailable";
            throw EditorialCatalogException.unavailable();
        } catch (AccessDeniedException denied) {
            outcome = "denied";
            throw denied;
        } finally {
            record(operation, outcome, System.nanoTime() - started);
        }
    }

    private void record(String operation, String outcome, long nanos) {
        Timer.builder(METRIC).description("Editor display-name operations by result")
                .tag("operation", operation).tag("outcome", outcome)
                .register(meters).record(nanos, TimeUnit.NANOSECONDS);
        log.atInfo()
                .addKeyValue("event.action", "editorial-" + operation)
                .addKeyValue("event.outcome", "success".equals(outcome) ? "success" : "failure")
                .addKeyValue("editorialOperation", operation)
                .addKeyValue("editorialOutcome", outcome)
                .log("Editorial operation finished: operation={}, outcome={}", operation, outcome);
    }
}
