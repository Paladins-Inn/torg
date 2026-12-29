/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.persistence.history.HistoryBoundary;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.core.Ordered;
import org.springframework.transaction.interceptor.BeanFactoryTransactionAttributeSourceAdvisor;

/**
 * Surrounds the transactions of the use cases of the DCIS with the boundary of the history (ADR-049, ADR-053): the entries
 * are written after the transaction has ended and its connection is free, and before the use case returns.
 */
@Configuration(proxyBeanMethods = false)
public class HistoryBoundaryConfiguration {
    // Explicit constructor: the class has only a static factory method, so Checkstyle takes it for a utility class.
    private HistoryBoundaryConfiguration() {
    }

    /**
     * A static factory method with the infrastructure role, like the advisor of the transactions: the auto proxy creator
     * reads both before the other beans exist.
     *
     * @param transactions the advisor of the transactions of the use cases ({@code torg-persistence}); its use cases get
     *                     the boundary.
     * @param beans        finds the writer when the first use case runs.
     * @return the advisor, which runs outside the transactions.
     */
    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor historyBoundaryAdvisor(
            @Qualifier("torgUseCaseTransactionAdvisor") final BeanFactoryTransactionAttributeSourceAdvisor transactions,
            final BeanFactory beans) {
        DefaultPointcutAdvisor advisor = new DefaultPointcutAdvisor(transactions.getPointcut(),
                new HistoryBoundary(() -> beans.getBean(HistoryWriter.class)));
        advisor.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return advisor;
    }
}
