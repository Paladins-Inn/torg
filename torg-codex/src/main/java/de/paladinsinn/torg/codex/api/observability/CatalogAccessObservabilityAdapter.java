/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.torg.codex.application.port.out.CatalogAccessObserver;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * Driven adapter reporting catalog entries hidden by the DRM because they have no product
 * assignment (ADR-019, FR-016/FR-017).
 *
 * <p>Every call logs one {@code WARN} with the structured fields {@code catalogArea},
 * {@code entryId} and {@code entryName} and increments the counter
 * {@value #COUNTER_NAME} tagged only with the bounded {@code area}. No caller data is recorded.
 */
@Slf4j
@Component
public class CatalogAccessObservabilityAdapter implements CatalogAccessObserver {

    /** The Micrometer name of the counter of entries without product assignment. */
    public static final String COUNTER_NAME = "torg.codex.catalog.entries.without.products";

    private final Map<EntityType, Counter> counters = new EnumMap<>(EntityType.class);

    /**
     * Registers one counter per catalog area.
     *
     * @param registry the meter registry
     */
    public CatalogAccessObservabilityAdapter(final MeterRegistry registry) {
        for (EntityType area : EntityType.values()) {
            counters.put(area, Counter.builder(COUNTER_NAME)
                    .description("Catalog entries without product assignment encountered and hidden by the DRM")
                    .tag("area", area.tag())
                    .register(registry));
        }
    }

    @Override
    public void entryWithoutProducts(final EntityType area, final UUID id, final String name) {
        log.atWarn()
                .addKeyValue("catalogArea", area.tag())
                .addKeyValue("entryId", id)
                .addKeyValue("entryName", name)
                .log("Catalog entry without product assignment hidden by DRM: area={}, id={}, name={}", area.tag(), id, name);
        counters.get(area).increment();
    }
}
