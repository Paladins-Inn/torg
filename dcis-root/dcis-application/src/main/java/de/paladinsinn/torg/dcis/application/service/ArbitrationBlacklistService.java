/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationBlacklistNotice;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Notes a new blacklist entry in the arbitrations (ADR-060): when a party puts the preceding judge of an active
 * arbitration on its own blacklist, the arbitration records it in its history, and the judge keeps the case. The entry
 * names the user profiles by their ids, like the other history entries of an arbitration (ADR-053). Logs carry ids
 * only.
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class ArbitrationBlacklistService implements ArbitrationBlacklistNotice {
    @NonNull
    private final ArbitrationPersistencePort persistence;
    /** The domain events; their listener writes the history entries (ADR-053). */
    @NonNull
    private final DcisEventPort events;

    @Override
    public List<UUID> affected(final UUID party, final Collection<UUID> blocked) {
        return arbitrationsOf(party, blocked).stream().map(Arbitration::getId).toList();
    }

    @Override
    public List<UUID> judgesStay(final OperativeCaller caller, final UUID party, final Collection<UUID> blocked) {
        List<Arbitration> affected = arbitrationsOf(party, blocked);
        for (Arbitration arbitration : affected) {
            // Private: a blacklist is private (ADR-056), so the other parties do not learn of it (ADR-060).
            events.publish(new ArbitrationEvent(DcisChange.NOTED, arbitration, EventHistory.of(caller.profileId(),
                    null, HistoryEntries.privateAction(HistoryOwner.of(arbitration), HistoryAction.BLACKLISTED, party,
                            arbitration.getJudge()))));
            log.info("Judge on the blacklist of a party keeps the arbitration. arbitration={}, party={}",
                    arbitration.getId(), party);
        }
        return affected.stream().map(Arbitration::getId).toList();
    }

    private List<Arbitration> arbitrationsOf(final UUID party, final Collection<UUID> blocked) {
        return blocked.stream().sorted().distinct()
                .flatMap(judge -> persistence.findActiveByJudge(judge).stream())
                .filter(arbitration -> arbitration.isParty(party))
                .sorted(Comparator.comparing(Arbitration::getId))
                .toList();
    }
}
