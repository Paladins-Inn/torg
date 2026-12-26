/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionDefinition;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** The transactions of the use cases by their driving ports (ADR-049), with synthetic ports. */
class PortTransactionAttributeSourceTest {
    private final PortTransactionAttributeSource source = new PortTransactionAttributeSource(
            Map.of(ReadPort.class, true, WritePort.class, false), Map.of(WritePort.class, Set.of("peek")));

    interface ReadPort {
        String read();

        String both();
    }

    interface WritePort {
        void write();

        String peek();

        String both();
    }

    interface OtherPort {
        void other();
    }

    static class UseCase implements ReadPort, WritePort, OtherPort {
        @Override
        public String read() {
            return "read";
        }

        @Override
        public String both() {
            return "both";
        }

        @Override
        public void write() {
            // a command
        }

        @Override
        public String peek() {
            return "peek";
        }

        @Override
        public void other() {
            // no port of the source
        }
    }

    @Test
    void theMethodsOfAReadOnlyPortRunReadOnly() throws Exception {
        var attribute = source.getTransactionAttribute(UseCase.class.getMethod("read"), UseCase.class);

        assertThat(attribute.isReadOnly()).isTrue();
        assertThat(attribute.getPropagationBehavior()).isEqualTo(TransactionDefinition.PROPAGATION_REQUIRED);
    }

    @Test
    void aMethodOfAReadWritePortRunsReadWriteEvenIfAReadOnlyPortDeclaresItToo() throws Exception {
        assertThat(source.getTransactionAttribute(UseCase.class.getMethod("write"), UseCase.class).isReadOnly())
                .isFalse();
        assertThat(source.getTransactionAttribute(UseCase.class.getMethod("both"), UseCase.class).isReadOnly())
                .isFalse();
    }

    @Test
    void aReadOnlyMethodOfAReadWritePortRunsReadOnly() throws Exception {
        assertThat(source.getTransactionAttribute(UseCase.class.getMethod("peek"), UseCase.class).isReadOnly())
                .isTrue();
    }

    @Test
    void otherMethodsRunWithoutTransaction() throws Exception {
        assertThat(source.getTransactionAttribute(UseCase.class.getMethod("other"), UseCase.class)).isNull();
        assertThat(source.getTransactionAttribute(UseCase.class.getMethod("toString"), UseCase.class)).isNull();
    }

    @Test
    void withoutTargetClassTheDeclaringPortDecidesAndTheResultIsCached() throws Exception {
        var method = ReadPort.class.getMethod("read");

        var first = source.getTransactionAttribute(method, null);

        assertThat(first.isReadOnly()).isTrue();
        assertThat(source.getTransactionAttribute(method, null)).isSameAs(first);
    }
}
