/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.CodexFactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.UnknownCosmException;
import de.paladinsinn.torg.dcis.application.port.out.CosmPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.domain.model.CodexFaction;
import de.paladinsinn.torg.dcis.domain.model.Cosm;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Takes over the factions of the Torg Codex (ADR-003, ADR-043). */
@Slf4j
@RequiredArgsConstructor
public class CodexFactionService implements CodexFactionCommand {
    /** The key of the history entry of a faction that the Torg Codex deleted and that still has active operatives. */
    static final String WITHDRAWN = "history.faction.withdrawn";
    @NonNull
    private final FactionPersistencePort persistence;
    @NonNull
    private final CosmPersistencePort cosms;
    @NonNull
    private final FactionNamingPolicy policy;
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public Optional<Faction> takeOver(final CodexFaction source) {
        Optional<Faction> stored = persistence.findById(source.id());
        Long known = stored.map(Faction::getCodexRevision).orElse(null);
        if (known != null && known > source.revision()) {
            log.debug("Outdated faction of the Torg Codex ignored. faction={}, revision={}, known={}", source.id(),
                    source.revision(), known);
            return Optional.empty();
        }
        if (stored.isEmpty() && persistence.slugExists(source.slug())) {
            log.warn("Faction of the Torg Codex refused: another faction has the slug. faction={}, slug={}",
                    source.id(), source.slug());
            return Optional.empty();
        }
        Faction before = stored.orElseGet(() -> newFaction(source));
        Faction after = lifecycle(before.withCodexState(source, cosmOf(source, before),
                cosm(Cosm.UNKNOWN)), source.deleted());
        List<Violation> violations = policy.violationsOf(after);
        if (!violations.isEmpty()) {
            log.warn("Faction of the Torg Codex refused: data is invalid. faction={}, slug={}, errors={}", source.id(),
                    source.slug(), violations);
            return Optional.empty();
        }
        return Optional.of(save(stored, after)).filter(faction -> !source.deleted());
    }

    /** A new faction has the ID of the Torg Codex. A hidden cosm is the cosm {@code unknown} until it is published. */
    private Faction newFaction(final CodexFaction source) {
        Cosm unknown = cosm(Cosm.UNKNOWN);
        return Faction.newFor(source.slug(), source.name(), null, unknown.slug(), unknown.id(), null, clock).toBuilder()
                .id(source.id()).build();
    }

    /** The cosm of a faction never changes; only the cosm {@code unknown} of a hidden one is replaced when it is free. */
    private Cosm cosmOf(final CodexFaction source, final Faction before) {
        return source.cosm() == null || !Cosm.UNKNOWN.equals(before.getCosm()) ? null : cosm(source.cosm());
    }

    private Cosm cosm(final String slug) {
        return cosms.findBySlug(slug).orElseThrow(() -> new UnknownCosmException(slug));
    }

    private Faction lifecycle(final Faction faction, final boolean deleted) {
        if (!deleted) {
            return faction.reinstate();
        }
        if (faction.isDeleted()) {
            return faction;
        }
        return persistence.countActiveOperatives(faction.getSlug()) > 0 ? faction.withdraw(clock)
                : faction.reinstate().delete(clock);
    }

    private Faction save(final Optional<Faction> stored, final Faction after) {
        if (stored.isPresent() && sameState(stored.get(), after)) {
            // Only a new revision: neither a history entry nor an event.
            return Objects.equals(stored.get().getCodexRevision(), after.getCodexRevision()) ? stored.get()
                    : persistence.save(after);
        }
        Faction saved = persistence.save(after);
        HistoryAction action = action(stored, after);
        EventHistoryEntry entry = after.isWithdrawn()
                ? HistoryEntries.text(HistoryOwnerType.FACTION, after.getId(), WITHDRAWN, false)
                : HistoryEntries.change(HistoryOwner.of(after), action);
        events.publish(new FactionEvent(change(action), saved, EventHistory.of(null, null, entry)));
        log.info("Faction of the Torg Codex taken over. faction={}, slug={}, revision={}, action={}, withdrawn={}",
                after.getId(), after.getSlug(), after.getCodexRevision(), action, after.isWithdrawn());
        return saved;
    }

    private static boolean sameState(final Faction before, final Faction after) {
        return Objects.equals(before.getName(), after.getName())
                && Objects.equals(before.getDescription(), after.getDescription())
                && Objects.equals(before.getSystemName(), after.getSystemName())
                && Objects.equals(before.getCosm(), after.getCosm())
                && Objects.equals(before.getDeleted(), after.getDeleted())
                && Objects.equals(before.getWithdrawn(), after.getWithdrawn());
    }

    private static HistoryAction action(final Optional<Faction> stored, final Faction after) {
        boolean wasDeleted = stored.map(Faction::isDeleted).orElse(false);
        if (after.isDeleted() && !wasDeleted) {
            return HistoryAction.DELETED;
        }
        if (stored.isEmpty()) {
            return HistoryAction.CREATED;
        }
        return wasDeleted && !after.isDeleted() ? HistoryAction.RESTORED : HistoryAction.MODIFIED;
    }

    private static DcisChange change(final HistoryAction action) {
        return switch (action) {
            case CREATED -> DcisChange.CREATED;
            case DELETED -> DcisChange.DELETED;
            default -> DcisChange.UPDATED;
        };
    }
}
