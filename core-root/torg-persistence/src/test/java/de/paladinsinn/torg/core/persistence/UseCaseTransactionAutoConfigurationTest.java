/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import de.paladinsinn.torg.core.persistence.sample.SampleService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.BeanFactoryTransactionAttributeSourceAdvisor;
import org.springframework.transaction.support.SimpleTransactionStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UseCaseTransactionAutoConfigurationTest {
    private static final String PACKAGES = "torg.transactions.use-cases.service-packages="
            + "de.paladinsinn.torg.core.persistence.sample";

    private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);

    private ApplicationContextRunner runner() {
        when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(AopAutoConfiguration.class,
                        UseCaseTransactionAutoConfiguration.class))
                .withBean(PlatformTransactionManager.class, () -> manager)
                .withBean(SampleService.class, SampleService::new);
    }

    private TransactionDefinition lastDefinition() {
        ArgumentCaptor<TransactionDefinition> definition = ArgumentCaptor.forClass(TransactionDefinition.class);
        verify(manager).getTransaction(definition.capture());
        return definition.getValue();
    }

    @Test
    void aQueryRunsInAReadOnlyTransaction() {
        runner().withPropertyValues(PACKAGES).run(context -> {
            SampleService service = context.getBean(SampleService.class);

            assertThat(AopUtils.isAopProxy(service)).isTrue();
            assertThat(service.read()).isEqualTo("read");
            assertThat(lastDefinition().isReadOnly()).isTrue();
        });
    }

    @Test
    void aCommandRunsInAReadWriteTransaction() {
        runner().withPropertyValues(PACKAGES).run(context -> {
            assertThat(context.getBean(SampleService.class).write()).isEqualTo("write");
            assertThat(lastDefinition().isReadOnly()).isFalse();
        });
    }

    @Test
    void theSuffixesAreConfigurable() {
        runner().withPropertyValues(PACKAGES, "torg.transactions.use-cases.read-write-suffixes=Query",
                "torg.transactions.use-cases.read-only-suffixes=Command").run(context -> {
            assertThat(context.getBean(SampleService.class).read()).isEqualTo("read");
            assertThat(lastDefinition().isReadOnly()).isFalse();
        });
    }

    @Test
    void withoutThePackagesNoUseCaseHasATransaction() {
        runner().run(context -> {
            assertThat(context).doesNotHaveBean(BeanFactoryTransactionAttributeSourceAdvisor.class);
            assertThat(AopUtils.isAopProxy(context.getBean(SampleService.class))).isFalse();
        });
    }
}
