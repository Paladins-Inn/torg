/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointVisibility;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionXpQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionXpPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.FactionXpEvent;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Use cases for the XP accounts of the factions (ADR-062): everybody reads the balances; {@code JUDGE}, {@code ORGA},
 * and {@code ADMIN} set a balance directly, with optimistic locking and a {@code public} history entry of the faction
 * (ADR-053). The ratings of decision points book XP through {@link DecisionPointService}.
 *
 * @author klenkes74
 * @since 2.1.1
 */
@Slf4j
@RequiredArgsConstructor
public class FactionXpService implements FactionXpQuery, FactionXpCommand {
    /** The key of the history entry of a direct change; {@code {0}} the old, {@code {1}} the new balance. */
    static final String CHANGED_KEY = "history.faction.xp-changed";

    @NonNull
    private final FactionPersistencePort factions;
    @NonNull
    private final FactionXpPersistencePort accounts;
    /** The domain events of the changes; their listeners write the history (ADR-053) and send them (ADR-003). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public FactionXp balance(final String faction) {
        return account(requireActive(faction));
    }

    @Override
    public Map<String, FactionXp> balances() {
        Map<UUID, FactionXp> stored = accounts.findAll().stream()
                .collect(Collectors.toMap(FactionXp::getFaction, Function.identity()));
        Map<String, FactionXp> result = new LinkedHashMap<>();
        for (Faction faction : factions.findAllActive()) {
            FactionXp account = stored.get(faction.getId());
            result.put(faction.getSlug(), account == null
                    ? FactionXp.empty(faction.getId(), faction.getSlug())
                    : account.toBuilder().slug(faction.getSlug()).build());
        }
        return result;
    }

    @Override
    public FactionXp change(final String faction, final int balance, final Integer expectedBalance,
                            final String historyEntry, final OperativeCaller caller) {
        log.debug("Changing the XP of a faction. faction={}, caller={}", faction, caller.logId());
        Faction found = requireActive(faction);
        if (!DecisionPointVisibility.canChangeXp(caller)) {
            log.info("XP change denied: the caller is neither judge, orga, nor admin. caller={}, faction={}",
                    caller.logId(), faction);
            throw new OperativeAccessDeniedException(caller.logId(), found.getId());
        }
        FactionXp account = account(found);
        List<Violation> violations = new ArrayList<>();
        if (balance < 0 || balance > FactionXp.MAX_BALANCE) {
            violations.add(Violation.of("balance", Violation.RANGE, 0, FactionXp.MAX_BALANCE));
        }
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            log.info("XP not changed: data is invalid. faction={}, errors={}", faction, violations);
            throw new InvalidDecisionPointException(violations);
        }
        // The caller names the balance that the page showed: a second submit, or a booking of somebody else in between,
        // is refused.
        if (expectedBalance == null || expectedBalance != account.getBalance()) {
            log.info("XP not changed: booked by another user or twice. faction={}, expected={}, actual={}",
                    faction, expectedBalance, account.getBalance());
            throw new ConcurrentChangeException(HistoryOwnerType.FACTION, found.getId());
        }
        if (balance == account.getBalance()) {
            log.debug("XP of a faction unchanged. faction={}, balance={}", faction, balance);
            return account;
        }
        FactionXp result = accounts.save(account.withBalance(balance, clock));
        events.publish(new FactionXpEvent(DcisChange.UPDATED, result, EventHistory.of(caller.profileId(),
                historyEntry, HistoryEntries.text(HistoryOwnerType.FACTION, found.getId(), CHANGED_KEY, true,
                        String.valueOf(account.getBalance()), String.valueOf(balance)))));
        log.info("XP of a faction changed. faction={}, balance={}, caller={}", faction, balance, caller.logId());
        return result;
    }

    private Faction requireActive(final String faction) {
        return factions.findBySlug(faction).filter(found -> !found.isDeleted()).orElseThrow(() -> {
            log.info("Faction not found for its XP. faction={}", faction);
            return new FactionNotFoundException(faction);
        });
    }

    private FactionXp account(final Faction faction) {
        return accounts.find(faction.getId())
                .map(account -> account.toBuilder().slug(faction.getSlug()).build())
                .orElseGet(() -> FactionXp.empty(faction.getId(), faction.getSlug()));
    }
}
