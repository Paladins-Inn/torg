/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.out.FactionXpPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.FactionXpEntityMapper;
import de.paladinsinn.torg.dcis.data.model.FactionXpAccount;
import de.paladinsinn.torg.dcis.data.repository.FactionXpAccountRepository;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link FactionXpPersistencePort}: the XP accounts of the factions (ADR-062), with
 * optimistic locking by the version of the account.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaFactionXpPersistenceAdapter implements FactionXpPersistencePort {
    @NonNull
    private final FactionXpAccountRepository repository;
    @NonNull
    private final FactionXpEntityMapper mapper;
    @NonNull
    private final HistoryPersistencePort history;

    @Override
    public Optional<FactionXp> find(final UUID faction) {
        return repository.findById(faction).map(mapper::toDomain);
    }

    @Override
    public List<FactionXp> findAll() {
        return repository.findAll().stream().map(mapper::toDomain).toList();
    }

    @Override
    @Transactional
    public FactionXp save(final FactionXp account, final HistoryEntry entry) {
        // One transaction: the account and the entry of its change are stored together or not at all (ADR-053).
        Optional<FactionXpAccount> existing = repository.findById(account.getFaction());
        Integer stored = existing.map(FactionXpAccount::getVersion).orElse(null);
        if (!Objects.equals(account.getVersion(), stored)) {
            // A booking or a change of another user since the account was read; nothing is overwritten.
            log.info("XP account not saved: changed by another user. faction={}, expected={}, actual={}",
                    account.getFaction(), account.getVersion(), stored);
            throw new ConcurrentChangeException(HistoryOwnerType.FACTION, account.getFaction(), account.getVersion(),
                    stored);
        }
        FactionXpAccount entity = existing.orElseGet(() -> mapper.toEntity(account));
        existing.ifPresent(found -> mapper.update(account, found));
        FactionXp result;
        try {
            result = mapper.toDomain(repository.saveAndFlush(entity));
        } catch (ObjectOptimisticLockingFailureException | DataIntegrityViolationException changed) {
            // Another transaction changed or created the account after it was read in this one.
            log.info("XP account not saved: changed by another user while saving. faction={}", account.getFaction());
            throw new ConcurrentChangeException(HistoryOwnerType.FACTION, account.getFaction(), account.getVersion(),
                    null);
        }
        history.append(entry);
        log.debug("Saved XP account. faction={}, balance={}", result.getFaction(), result.getBalance());
        return result.toBuilder().slug(account.getSlug()).build();
    }
}
