/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import de.paladinsinn.torg.core.persistence.sample.SampleCommand;
import de.paladinsinn.torg.core.persistence.sample.SampleLogin;
import de.paladinsinn.torg.core.persistence.sample.SampleQuery;
import de.paladinsinn.torg.core.persistence.sample.SampleService;
import de.paladinsinn.torg.core.persistence.sample.inner.InnerSampleService;
import de.paladinsinn.torg.core.persistence.samplex.OtherService;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.TransactionAttribute;

import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UseCaseTransactionAttributeSourceTest {
    private static final String PACKAGE = "de.paladinsinn.torg.core.persistence.sample";

    private final UseCaseTransactionAttributeSource source = new UseCaseTransactionAttributeSource(
            new UseCaseTransactionProperties(List.of(PACKAGE), List.of("Query"), List.of("Command", "Login")));

    private static Method method(final Class<?> type, final String name) throws NoSuchMethodException {
        return type.getMethod(name);
    }

    @Test
    void aMethodOfAReadOnlyPortRunsInAReadOnlyTransaction() throws Exception {
        TransactionAttribute attribute = source.getTransactionAttribute(method(SampleService.class, "read"),
                SampleService.class);

        assertThat(attribute).isNotNull();
        assertThat(attribute.isReadOnly()).isTrue();
        assertThat(attribute.getPropagationBehavior()).isEqualTo(TransactionDefinition.PROPAGATION_REQUIRED);
    }

    @Test
    void aMethodOfAReadWritePortRunsInAReadWriteTransaction() throws Exception {
        assertThat(source.getTransactionAttribute(method(SampleService.class, "write"), SampleService.class)
                .isReadOnly()).isFalse();
        assertThat(source.getTransactionAttribute(method(SampleService.class, "signIn"), SampleService.class)
                .isReadOnly()).isFalse();
    }

    @Test
    void aDefaultMethodOfAPortIsPartOfThePort() throws Exception {
        assertThat(source.getTransactionAttribute(method(SampleCommand.class, "writeDefault"), SampleService.class)
                .isReadOnly()).isFalse();
    }

    @Test
    void aMethodThatAReadWritePortDeclaresToRunsInAReadWriteTransactionEvenIfAQueryDeclaresItToo() throws Exception {
        assertThat(source.getTransactionAttribute(method(SampleService.class, "both"), SampleService.class)
                .isReadOnly()).isFalse();
    }

    @Test
    void aMethodThatNoPortDeclaresRunsWithoutATransactionOfItsOwn() throws Exception {
        assertThat(source.getTransactionAttribute(method(SampleService.class, "helper"), SampleService.class)).isNull();
        assertThat(source.getTransactionAttribute(Object.class.getMethod("toString"), SampleService.class)).isNull();
    }

    @Test
    void theTargetClassDefaultsToTheClassThatDeclaresTheMethod() throws Exception {
        assertThat(source.getTransactionAttribute(method(SampleService.class, "read"), null).isReadOnly()).isTrue();
    }

    @Test
    void aClassOutsideTheConfiguredPackagesIsNoCandidate() throws Exception {
        assertThat(source.isCandidateClass(SampleService.class)).isTrue();
        assertThat(source.isCandidateClass(InnerSampleService.class)).isTrue();
        assertThat(source.isCandidateClass(OtherService.class)).isFalse();
        assertThat(source.isCandidateClass(String.class)).isFalse();
        assertThat(source.getTransactionAttribute(method(OtherService.class, "read"), OtherService.class)).isNull();
    }

    @Test
    void theAttributeOfAMethodIsCached() throws Exception {
        Method read = method(SampleService.class, "read");

        assertThat(source.getTransactionAttribute(read, SampleService.class))
                .isSameAs(source.getTransactionAttribute(read, SampleService.class));
        assertThat(source.getTransactionAttribute(method(SampleService.class, "helper"), SampleService.class)).isNull();
        assertThat(source.getTransactionAttribute(method(SampleService.class, "helper"), SampleService.class)).isNull();
    }

    @Test
    void thePortsAreMarkedBySuffixOnly() {
        assertThat(SampleQuery.class.getSimpleName()).endsWith("Query");
        assertThat(SampleCommand.class.getSimpleName()).endsWith("Command");
        assertThat(SampleLogin.class.getSimpleName()).endsWith("Login");
    }
}
