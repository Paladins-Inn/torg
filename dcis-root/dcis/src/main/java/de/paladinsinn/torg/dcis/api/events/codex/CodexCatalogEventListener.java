/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.codex;

import de.paladinsinn.torg.dcis.application.port.in.CodexCosmCommand;
import de.paladinsinn.torg.dcis.application.port.in.CodexFactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.CodexFaction;
import de.paladinsinn.torg.dcis.domain.model.CodexMarkup;
import de.paladinsinn.torg.dcis.domain.model.Cosm;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.FactionImagePolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Receives the events of the factions and the cosms that the consumer of the subscription {@code codex-events} of
 * {@code torg-events} publishes as local Spring events, and hands them to the use cases (ADR-003, ADR-043). It runs in the
 * thread of the consumer with a cleared security context, so the history and the change log name no user. A failure
 * rejects the message for the dead letter queue, which tries it again.
 *
 * <p>The texts of a faction are stored first. Each image follows in a transaction of its own, and only if its address
 * changed. An image that cannot be loaded is logged and left out; the next event of the faction tries it again.
 */
@Slf4j
@RequiredArgsConstructor
public class CodexCatalogEventListener {
    /** The caller of the image use cases: it has the rights of an administrator and no user profile. */
    static final OperativeCaller CALLER = new OperativeCaller("torg-codex", Set.of("ADMIN"));
    private final CodexFactionCommand factions;
    private final CodexCosmCommand cosms;
    private final FactionImageCommand images;

    /**
     * @param event an event of a cosm.
     */
    @EventListener
    public void on(final CodexCosmEvent event) {
        CosmData data = event.data();
        cosms.takeOver(new Cosm(data.id(), data.slug(), data.name(), null, data.revision()), event.deleted());
    }

    /**
     * @param event an event of a faction.
     */
    @EventListener
    public void on(final CodexFactionEvent event) {
        FactionData data = event.data();
        factions.takeOver(new CodexFaction(data.id(), data.revision(), event.deleted(), data.restricted(), data.slug(),
                data.name(), data.cosm(), data.systemName(), CodexMarkup.readable(data.description())))
                .ifPresent(faction -> {
                    takeOver(faction, FactionImageKind.LOGO, data.logoUrl());
                    takeOver(faction, FactionImageKind.FAVICON, data.faviconUrl());
                    takeOver(faction, FactionImageKind.SYMBOL, data.iconUrl());
                });
    }

    private void takeOver(final Faction faction, final FactionImageKind kind, final String url) {
        FactionImage stored = faction.image(kind);
        // The DCIS stores the source without query and fragment, so it compares in that form.
        if (stored == null ? url == null : url != null && Objects.equals(stored.sourceUrl(), FactionImagePolicy.sourceOf(url))) {
            return;
        }
        FactionImageChange change = url == null ? FactionImageChange.remove(kind)
                : FactionImageChange.importFrom(kind, url, null);
        try {
            images.changeImages(faction.getId(), List.of(change), null, CALLER);
        } catch (InvalidFactionException e) {
            log.warn("Image of a faction of the Torg Codex not taken over. faction={}, kind={}, errors={}",
                    faction.getId(), kind, e.violationCodes());
        }
    }
}
