/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPage;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionalSystemInformationUseCasesTest {
    private static final SystemInformationCaller ADMIN = new SystemInformationCaller("admin", true);

    @Mock
    private SystemInformationQuery query;
    @Mock
    private SystemInformationCommand command;
    @Mock
    private PlatformTransactionManager transactionManager;
    private final AtomicInteger afterWrite = new AtomicInteger();
    private TransactionalSystemInformationUseCases useCases;
    private final SystemInformation message = SystemInformation.builder().id(UUID.randomUUID()).build();
    private final SystemInformationDraft draft = new SystemInformationDraft(Map.of("en", "x"), null, null);

    @BeforeEach
    void setUp() {
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        useCases = new TransactionalSystemInformationUseCases(query, command, transactionManager,
                afterWrite::incrementAndGet);
    }

    private List<TransactionDefinition> definitions(final int count) {
        var captor = ArgumentCaptor.forClass(TransactionDefinition.class);
        verify(transactionManager, times(count)).getTransaction(captor.capture());
        return captor.getAllValues();
    }

    @Test
    void queriesRunInReadOnlyTransactions() {
        var page = new SystemInformationPage(List.of(), 0, 10, 0);
        when(query.findCurrent()).thenReturn(Optional.of(message));
        when(query.findShown()).thenReturn(Optional.empty());
        when(query.findById(message.getId(), ADMIN)).thenReturn(Optional.of(message));
        when(query.findHistory(0, 10, ADMIN)).thenReturn(page);

        assertThat(useCases.findCurrent()).contains(message);
        assertThat(useCases.findShown()).isEmpty();
        assertThat(useCases.findById(message.getId(), ADMIN)).contains(message);
        assertThat(useCases.findHistory(0, 10, ADMIN)).isSameAs(page);

        assertThat(definitions(4)).allMatch(TransactionDefinition::isReadOnly);
        assertThat(afterWrite).hasValue(0);
    }

    @Test
    void commandsRunInReadWriteTransactionsAndTellTheListenerAfterwards() {
        when(command.publish(draft, ADMIN)).thenReturn(message);
        when(command.edit(message.getId(), 1L, draft, ADMIN)).thenReturn(message);
        when(command.withdraw(ADMIN)).thenReturn(Optional.of(message));

        assertThat(useCases.publish(draft, ADMIN)).isSameAs(message);
        assertThat(useCases.edit(message.getId(), 1L, draft, ADMIN)).isSameAs(message);
        assertThat(useCases.withdraw(ADMIN)).contains(message);

        assertThat(definitions(3)).noneMatch(TransactionDefinition::isReadOnly);
        assertThat(afterWrite).hasValue(3);
    }

    @Test
    void aFailedCommandRollsBackWithoutTellingTheListener() {
        when(command.withdraw(ADMIN)).thenThrow(new IllegalStateException("failed"));

        assertThatThrownBy(() -> useCases.withdraw(ADMIN)).isInstanceOf(IllegalStateException.class);

        verify(transactionManager).rollback(any());
        assertThat(afterWrite).hasValue(0);
    }
}
