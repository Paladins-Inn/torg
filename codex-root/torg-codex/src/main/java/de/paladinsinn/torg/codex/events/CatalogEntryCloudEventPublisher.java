/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import de.paladinsinn.torg.codex.application.port.in.CatalogEntryRepeated;
import de.paladinsinn.torg.codex.application.port.in.CatalogEntrySnapshotQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntriesRelated;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntryDeleted;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntrySaved;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Publishes the changes of the catalog entries besides the factions and the cosms as the events of the event catalogue
 * (ADR-003, ADR-019); {@link CatalogCloudEventPublisher} publishes those two. It maps the domain events of the editorial
 * catalog to the event classes of this package and publishes them as Spring events. {@code torg-events} sends them to
 * the exchange of the Torg Codex after the commit and drops them on a rollback; without the broker they stay local.
 *
 * <p>The events carry only what an anonymous reader sees ({@link CatalogEntrySnapshotQuery}); an entry that no reader
 * finds sends nothing. A new entry that an anonymous reader cannot read at all sends its purchase teaser as
 * {@link TeaserCreatedV1} too. Every message expires after {@code torg.codex.events.ttl}.
 */
@RequiredArgsConstructor
public class CatalogEntryCloudEventPublisher {
    private final CatalogEntrySnapshotQuery snapshots;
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
        switch (event.payload()) {
            case EditorialEntrySaved saved -> saved(saved);
            case CatalogEntryRepeated repeated ->
                    changed(repeated.area(), repeated.entry(), CatalogEntryEvents.Factories::updated);
            case EditorialEntriesRelated related -> related.entries()
                    .forEach(entry -> changed(entry.area(), entry.entry(), CatalogEntryEvents.Factories::updated));
            case EditorialEntryDeleted deleted -> deleted(deleted);
            default -> {
                // Another domain event: nothing to send.
            }
        }
    }

    private void saved(final EditorialEntrySaved saved) {
        if (!saved.created()) {
            changed(saved.area(), saved.entry(), CatalogEntryEvents.Factories::updated);
            return;
        }
        changed(saved.area(), saved.entry(), CatalogEntryEvents.Factories::created);
        area(saved.area()).flatMap(area -> snapshots.teaserOf(area, saved.entry()))
                .ifPresent(teaser -> publisher.publishEvent(new TeaserCreatedV1(teaser, properties.ttl())));
    }

    private void changed(final String slug, final UUID entry,
                         final Function<CatalogEntryEvents.Factories, CatalogEntryEvents.Factory> kind) {
        area(slug).ifPresent(area -> CatalogEntryEvents.of(area).ifPresent(factories -> snapshots.find(area, entry)
                .ifPresent(found -> publisher.publishEvent(kind.apply(factories).create(found.revision(), null,
                        found.state(), properties.ttl())))));
    }

    private void deleted(final EditorialEntryDeleted deleted) {
        area(deleted.area()).flatMap(CatalogEntryEvents::of).ifPresent(factories -> snapshots
                .lastStateOf(deleted.entry()).ifPresent(state -> publisher.publishEvent(factories.deleted().create(deleted.revision(),
                        OffsetDateTime.now(clock), state, properties.ttl()))));
    }

    /** The area of a slug if this publisher sends its events. */
    private Optional<CatalogArea> area(final String slug) {
        return Arrays.stream(CatalogArea.values()).filter(area -> area.slug().equals(slug))
                .filter(snapshots.areas()::contains).findFirst();
    }
}
