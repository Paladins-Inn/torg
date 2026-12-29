/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import de.paladinsinn.torg.codex.application.port.in.CatalogEntryRepeated;
import de.paladinsinn.torg.codex.application.port.in.CatalogSnapshotQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntryDeleted;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntrySaved;
import de.paladinsinn.torg.codex.domain.access.PublicCosm;
import de.paladinsinn.torg.codex.domain.access.PublicFaction;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.codex.domain.model.Faction;
import de.paladinsinn.torg.codex.domain.model.ImageReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.function.Function;

/**
 * Publishes the changes of the factions and the cosms as the events of the event catalogue (ADR-003). It maps the domain
 * events of the editorial catalog to the event classes of this package and publishes them as Spring events.
 * {@code torg-events} sends them to the exchange of the Torg Codex after the commit and drops them on a rollback;
 * without the broker they stay local.
 *
 * <p>The events carry only the public state ({@link CatalogSnapshotQuery}). An entry that no reader finds sends nothing.
 * A faction with images sends nothing either while the public address of the Torg Codex is not configured: without the
 * addresses, a receiver would take its images for removed.
 */
@Slf4j
@RequiredArgsConstructor
public class CatalogCloudEventPublisher {
    private static final String FACTIONS = CatalogArea.FACTION.slug();
    private static final String COSMS = CatalogArea.COSM.slug();
    private final CatalogSnapshotQuery snapshots;
    private final CatalogEventProperties properties;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    /**
     * Maps a domain event of the catalog; every other event is ignored.
     *
     * @param event the domain event of a use case
     */
    @EventListener
    public void on(final DomainEvent<?> event) {
        Object payload = event.payload();
        if (payload instanceof EditorialEntrySaved saved && saved.created()) {
            changed(saved.area(), saved.entry(), FactionCreatedV1::new, CosmCreatedV1::new);
        } else if (payload instanceof EditorialEntrySaved saved) {
            changed(saved.area(), saved.entry(), FactionUpdatedV1::new, CosmUpdatedV1::new);
        } else if (payload instanceof CatalogEntryRepeated repeated) {
            changed(repeated.area(), repeated.entry(), FactionUpdatedV1::new, CosmUpdatedV1::new);
        } else if (payload instanceof EditorialEntryDeleted deleted && deleted.entry() instanceof Faction faction) {
            snapshots.lastStateOf(faction).ifPresent(state ->
                    publish(state, deleted.revision(), OffsetDateTime.now(clock), FactionDeletedV1::new));
        }
    }

    private void changed(final String area, final UUID entry, final Function<FactionData, Object> faction,
                         final Function<CosmData, Object> cosm) {
        if (FACTIONS.equals(area)) {
            snapshots.findFaction(entry).ifPresent(found -> publish(found.state(), found.revision(), null, faction));
        } else if (COSMS.equals(area)) {
            snapshots.findCosm(entry).ifPresent(found -> {
                PublicCosm state = found.state();
                publisher.publishEvent(cosm.apply(new CosmData(state.id(), found.revision(), state.slug(), state.name())));
            });
        }
    }

    private void publish(final PublicFaction state, final long revision, final OffsetDateTime deleted,
                         final Function<FactionData, Object> event) {
        boolean images = state.logo() != null || state.favicon() != null || state.icon() != null;
        if (images && properties.publicBaseUrl().isEmpty()) {
            log.warn("Event of a faction with images not sent: torg.codex.events.public-base-url is empty. faction={}",
                    state.id());
            return;
        }
        publisher.publishEvent(event.apply(new FactionData(state.id(), revision, deleted, state.slug(), state.name(),
                state.restricted(), state.cosm(), state.systemName(), state.description(), state.publications(),
                address(state.logo()), address(state.favicon()), address(state.icon()))));
    }

    private String address(final UUID image) {
        return image == null ? null : properties.publicBaseUrl() + ImageReference.address(image);
    }
}
