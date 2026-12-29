/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialPreview;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Records the result of every editorial operation of both admin surfaces as one low-cardinality Micrometer timer
 * ({@value #METRIC}, tags {@code operation}, {@code area} and {@code outcome}) and one ECS log event, and translates
 * an unavailable authorization service into the shared {@link EditorialCatalogException.Reason#UNAVAILABLE} outcome.
 * Neither carries record identities, source, drafts, credentials or subject identifiers.
 */
@Slf4j
@RequiredArgsConstructor
class ObservedEditorialCatalog implements EditorialCatalog, EditorialPreview {
    /** Micrometer name of the editorial operation timer. */
    static final String METRIC = "torg.codex.editorial.operations";
    private static final String UNKNOWN_AREA = "unknown";
    private final EditorialCatalog catalog;
    private final EditorialPreview previews;
    private final MeterRegistry meters;

    @Override
    public Page search(String area, String query, int offset, int limit) {
        return observe("search", area, () -> catalog.search(area, query, offset, limit));
    }

    @Override
    public List<Field> fields(String area, UUID record) {
        return observe("fields", area, () -> catalog.fields(area, record));
    }

    @Override
    public Map<String, Object> initialValues(String area) {
        return observe("fields", area, () -> catalog.initialValues(area));
    }

    @Override
    public Record read(String area, UUID id) {
        return observe("read", area, () -> catalog.read(area, id));
    }

    @Override
    public Record create(String area, Change change) {
        return observe("create", area, () -> catalog.create(area, change));
    }

    @Override
    public Page choices(String area, ChoiceQuery query) {
        return observe("choices", area, () -> catalog.choices(area, query));
    }

    @Override
    public Record update(String area, UUID id, long expectedRevision, Change change) {
        return observe("update", area, () -> catalog.update(area, id, expectedRevision, change));
    }

    @Override
    public void delete(String area, UUID id, long expectedRevision) {
        observe("delete", area, () -> {
            catalog.delete(area, id, expectedRevision);
            return null;
        });
    }

    @Override
    public void validate(String area, UUID record, Change change) {
        observe("validate", area, () -> {
            catalog.validate(area, record, change);
            return null;
        });
    }

    @Override
    public Rendering preview(String area, UUID record, Change change, Set<String> owned) {
        return observe("preview", area, () -> previews.preview(area, record, change, owned));
    }

    private <T> T observe(String operation, String area, Supplier<T> call) {
        return observe(meters, operation, area, call);
    }

    /**
     * Runs an editorial operation and records its result.
     *
     * @param meters    the registry of the timer
     * @param operation the name of the operation
     * @param area      the category path segment as requested
     * @param call      the operation
     * @param <T>       the result
     * @return the result of the operation
     */
    static <T> T observe(MeterRegistry meters, String operation, String area, Supplier<T> call) {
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
            record(meters, operation, tag(area), outcome, System.nanoTime() - started);
        }
    }

    private static void record(MeterRegistry meters, String operation, String area, String outcome, long nanos) {
        Timer.builder(METRIC).description("Editorial catalog operations by result")
                .tag("operation", operation).tag("area", area).tag("outcome", outcome)
                .register(meters).record(nanos, TimeUnit.NANOSECONDS);
        log.atInfo()
                .addKeyValue("event.action", "editorial-" + operation)
                .addKeyValue("event.outcome", "success".equals(outcome) ? "success" : "failure")
                .addKeyValue("editorialOperation", operation)
                .addKeyValue("catalogArea", area)
                .addKeyValue("editorialOutcome", outcome)
                .log("Editorial operation finished: operation={}, area={}, outcome={}", operation, area, outcome);
    }

    private static String tag(String area) {
        return area == null ? UNKNOWN_AREA : CatalogArea.fromPathSegment(area).map(CatalogArea::slug).orElse(UNKNOWN_AREA);
    }
}
