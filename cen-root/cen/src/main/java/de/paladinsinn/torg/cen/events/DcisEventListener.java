/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import org.springframework.context.event.EventListener;

import java.util.Objects;

/**
 * Receives the DCIS events that the consumer of the subscription {@code dcis-events} of {@code torg-events} publishes
 * as local Spring events, and hands them to the ingestion (ADR-003, ADR-065). The listener runs in the thread of the
 * consumer with cleared security and tenant contexts; a failure rejects the message for the dead letter queue.
 */
public class DcisEventListener {
    private final SourceEventCommand ingestion;
    private final DcisEventMapper mapper;

    /**
     * @param ingestion the ingestion use case.
     * @param mapper    the mapper of the event data.
     */
    public DcisEventListener(final SourceEventCommand ingestion, final DcisEventMapper mapper) {
        this.ingestion = Objects.requireNonNull(ingestion, "ingestion");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    /**
     * @param event an event of a note to operatives.
     */
    @EventListener
    public void on(final NoteToOperativesEvent event) {
        ingestion.ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of a mission.
     */
    @EventListener
    public void on(final MissionEvent event) {
        ingestion.ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of a decision point.
     */
    @EventListener
    public void on(final DecisionPointEvent event) {
        ingestion.ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of a briefing.
     */
    @EventListener
    public void on(final BriefingEvent event) {
        ingestion.ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of a report.
     */
    @EventListener
    public void on(final ReportEvent event) {
        ingestion.ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of an operative.
     */
    @EventListener
    public void on(final OperativeEvent event) {
        ingestion.ingest(mapper.toSource(event));
    }
}
