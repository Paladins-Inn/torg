/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationChangeListener;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The events of the system information and their toasts (ADR-024, ADR-059). */
class SystemInformationToastListenerTest {
    private final List<Object> published = new ArrayList<>();
    private final SystemInformationToastListener listener = new SystemInformationToastListener(published::add);

    @Test
    void everyCompletedWriteUseCaseHasItsEventAndAFailedOneHasNone() {
        var command = mock(SystemInformationCommand.class);
        var transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var admin = new SystemInformationCaller("admin", true);
        var useCases = new TransactionalSystemInformationUseCases(mock(SystemInformationQuery.class), command,
                transactions, SystemInformationChangeListener.NO_OP, published::add);

        var message = useCases.publish(null, admin);
        useCases.edit(UUID.randomUUID(), 1L, null, admin);
        assertThat(message).isNull();
        when(command.withdraw(admin)).thenReturn(Optional.of(mock()), Optional.empty());
        useCases.withdraw(admin);
        useCases.withdraw(admin);
        when(command.publish(any(), any())).thenThrow(new IllegalStateException("refused"));
        assertThatIllegalStateException().isThrownBy(() -> useCases.publish(null, admin));

        assertThat(published).containsExactly(new SystemInformationSaved(), new SystemInformationSaved(),
                new SystemInformationDeleted());
    }

    @Test
    void theEventsAskForTheirToastsWithTheTextsOfTheBundles() {
        listener.on(new SystemInformationSaved());
        listener.on(new SystemInformationDeleted());

        assertThat(published).containsExactly(UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "system-information.notice.saved"),
                UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "system-information.notice.deleted"));
        assertThat(listener.text(SystemInformationToastListener.SAVED, List.of(), Locale.ENGLISH))
                .contains("The system information is saved.");
        assertThat(listener.text(SystemInformationToastListener.CONFLICT, List.of(), Locale.GERMAN)).isPresent();
        assertThat(listener.text("mission-saved", List.of(), Locale.ENGLISH)).isEmpty();
    }
}
