/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.persistence;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPage;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPersistencePort;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Optional;
import java.util.UUID;

/**
 * Driven adapter storing the system information through JPA (ADR-059). It declares no transactions of its own: every
 * use case runs in the transaction of {@code TransactionalSystemInformationUseCases} (ADR-049), and the repository
 * methods bring their own transactions for any other caller. This keeps the rule of the DCIS that only its persistence
 * module and the image function annotate transactions. Every save is flushed at once, so the former current message is
 * archived in the database before the next message becomes current.
 */
@RequiredArgsConstructor
public class JpaSystemInformationPersistenceAdapter implements SystemInformationPersistencePort {
    private static final Sort HISTORY_ORDER = Sort.by(Sort.Order.desc("archived"), Sort.Order.desc("created"));

    private final SystemInformationEntityRepository repository;
    private final SystemInformationEntityMapper mapper;

    @Override
    public SystemInformation save(final SystemInformation message) {
        try {
            return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(message)));
        } catch (OptimisticLockingFailureException e) {
            throw new SystemInformationConflictException("The system information " + message.getId()
                    + " was changed in the meantime.", e);
        } catch (DataIntegrityViolationException e) {
            throw new SystemInformationConflictException("Another system information became current at the same time.",
                    e);
        }
    }

    @Override
    public Optional<SystemInformation> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<SystemInformation> findCurrent() {
        return repository.findFirstByStatus(SystemInformationStatus.CURRENT).map(mapper::toDomain);
    }

    @Override
    public SystemInformationPage findArchived(final int page, final int size) {
        var found = repository.findByStatus(SystemInformationStatus.ARCHIVED, PageRequest.of(page, size, HISTORY_ORDER));
        return new SystemInformationPage(found.map(mapper::toDomain).getContent(), page, size,
                found.getTotalElements());
    }
}
