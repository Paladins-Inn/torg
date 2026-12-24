/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationChangeListener;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPage;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Runs each use case of the system information in one transaction, the way {@code torg-persistence} decides it from
 * the driving port (ADR-049): the methods of {@link SystemInformationQuery} read only, the methods of
 * {@link SystemInformationCommand} read and write. So replacing the current message archives the former one and stores
 * the new one atomically, whether the application lists the package of the service for the use-case transactions or
 * not; a surrounding transaction is joined. After a write has completed, the listener is told again, so that a memo
 * of the bar that was filled while the transaction ran is dropped as well.
 */
public class TransactionalSystemInformationUseCases implements SystemInformationQuery, SystemInformationCommand {
    private final SystemInformationQuery query;
    private final SystemInformationCommand command;
    private final TransactionTemplate reads;
    private final TransactionTemplate writes;
    private final SystemInformationChangeListener afterWrite;

    /**
     * @param query              the read use cases.
     * @param command            the write use cases.
     * @param transactionManager the transaction manager of the application.
     * @param afterWrite         told after every completed write use case.
     */
    // Explicit constructor: the transaction templates are derived from the transaction manager.
    public TransactionalSystemInformationUseCases(final SystemInformationQuery query,
                                                  final SystemInformationCommand command,
                                                  final PlatformTransactionManager transactionManager,
                                                  final SystemInformationChangeListener afterWrite) {
        this.query = query;
        this.command = command;
        this.reads = new TransactionTemplate(transactionManager);
        this.reads.setReadOnly(true);
        this.writes = new TransactionTemplate(transactionManager);
        this.afterWrite = afterWrite;
    }

    @Override
    public Optional<SystemInformation> findCurrent() {
        return read(query::findCurrent);
    }

    @Override
    public Optional<SystemInformation> findShown() {
        return read(query::findShown);
    }

    @Override
    public Optional<SystemInformation> findById(final UUID id, final SystemInformationCaller caller) {
        return read(() -> query.findById(id, caller));
    }

    @Override
    public SystemInformationPage findHistory(final int page, final int size, final SystemInformationCaller caller) {
        return read(() -> query.findHistory(page, size, caller));
    }

    @Override
    public SystemInformation publish(final SystemInformationDraft draft, final SystemInformationCaller caller) {
        return write(() -> command.publish(draft, caller));
    }

    @Override
    public SystemInformation edit(final UUID id, final Long version, final SystemInformationDraft draft,
                                  final SystemInformationCaller caller) {
        return write(() -> command.edit(id, version, draft, caller));
    }

    @Override
    public Optional<SystemInformation> withdraw(final SystemInformationCaller caller) {
        return write(() -> command.withdraw(caller));
    }

    private <T> T read(final Supplier<T> useCase) {
        return reads.execute(status -> useCase.get());
    }

    private <T> T write(final Supplier<T> useCase) {
        T result = writes.execute(status -> useCase.get());
        afterWrite.changed();
        return result;
    }
}
