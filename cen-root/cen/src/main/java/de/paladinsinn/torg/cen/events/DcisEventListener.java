/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.cen.application.port.in.CampaignEventCommand;
import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import de.paladinsinn.torg.cen.domain.SourceObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.dao.ConcurrencyFailureException;

import java.util.Objects;

/**
 * Receives the DCIS events that the consumer of the subscription {@code dcis-events} of {@code torg-events} publishes
 * as local Spring events, and hands them to the ingestion (ADR-003, ADR-065). The listener runs in the thread of the
 * consumer with cleared security and tenant contexts; a failure rejects the message for the dead letter queue.
 *
 * <p>An editor who saves an article while the event changes it wins the version check. The listener then hands the
 * event over again in a new transaction, which reads the text of the editor. So neither the text nor the event is lost,
 * and a pseudonymisation does not wait in the dead letter queue. The same applies if the database ends a deadlock between two
 * events, because their articles name the operatives of each other.</p>
 */
@Slf4j
public class DcisEventListener {
    /** How often an event is handed over if articles change at the same moment. */
    static final int MAX_ATTEMPTS = 3;

    private final SourceEventCommand ingestion;
    private final CampaignEventCommand campaigns;
    private final DcisEventMapper mapper;

    /**
     * @param ingestion the ingestion use case.
     * @param campaigns the use case of the campaign.
     * @param mapper    the mapper of the event data.
     */
    public DcisEventListener(final SourceEventCommand ingestion, final CampaignEventCommand campaigns,
                             final DcisEventMapper mapper) {
        this.ingestion = Objects.requireNonNull(ingestion, "ingestion");
        this.campaigns = Objects.requireNonNull(campaigns, "campaigns");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    /**
     * @param event an event of a note to operatives.
     */
    @EventListener
    public void on(final NoteToOperativesEvent event) {
        ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of a mission.
     */
    @EventListener
    public void on(final MissionEvent event) {
        ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of a decision point.
     */
    @EventListener
    public void on(final DecisionPointEvent event) {
        ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of a briefing.
     */
    @EventListener
    public void on(final BriefingEvent event) {
        ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of a debrief.
     */
    @EventListener
    public void on(final DebriefEvent event) {
        ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of a report.
     */
    @EventListener
    public void on(final ReportEvent event) {
        ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of an operative.
     */
    @EventListener
    public void on(final OperativeEvent event) {
        ingest(mapper.toSource(event));
    }

    /**
     * @param event an event of the campaign.
     */
    @EventListener
    public void on(final CampaignEvent event) {
        campaigns.update(mapper.toCampaign(event));
    }

    private void ingest(final SourceObject source) {
        int attempt = 1;
        while (true) {
            try {
                ingestion.ingest(source);
                return;
            } catch (ConcurrencyFailureException | ConcurrentArticleChangeException conflict) {
                if (attempt == MAX_ATTEMPTS) {
                    throw conflict;
                }
                log.info("Source event meets a parallel change and is repeated. kind={} id={} version={} attempt={}",
                        source.ref().kind(), source.ref().id(), source.version(), attempt);
                attempt++;
            }
        }
    }
}
