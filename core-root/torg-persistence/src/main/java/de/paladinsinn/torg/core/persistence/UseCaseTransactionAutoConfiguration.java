/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Role;
import org.springframework.core.env.Environment;
import org.springframework.transaction.interceptor.BeanFactoryTransactionAttributeSourceAdvisor;
import org.springframework.transaction.interceptor.TransactionInterceptor;

/**
 * Runs the use cases in transactions (ADR-049). It is active as soon as an application sets
 * {@code torg.transactions.use-cases.service-packages}, a comma-separated list of the packages of its use-case classes.
 * The use-case classes MUST NOT be {@code final}, because the advisor creates class-based proxies; the application
 * keeps its use-case classes free of framework annotations.
 */
@AutoConfiguration
@ConditionalOnClass({TransactionInterceptor.class, BeanFactoryTransactionAttributeSourceAdvisor.class})
@ConditionalOnProperty(prefix = UseCaseTransactionProperties.PREFIX, name = "service-packages")
public class UseCaseTransactionAutoConfiguration {
    private UseCaseTransactionAutoConfiguration() {
        // Only a static factory method of an advisor: the class is never instantiated.
    }

    /**
     * A static factory method with the infrastructure role: the auto proxy creator reads the advisors before the
     * configuration classes are available. The interceptor looks up the transaction manager when the first use case runs.
     */
    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static BeanFactoryTransactionAttributeSourceAdvisor torgUseCaseTransactionAdvisor(
            final Environment environment, final BeanFactory beanFactory) {
        UseCaseTransactionAttributeSource source = new UseCaseTransactionAttributeSource(Binder.get(environment)
                .bindOrCreate(UseCaseTransactionProperties.PREFIX, UseCaseTransactionProperties.class));
        TransactionInterceptor interceptor = new TransactionInterceptor();
        interceptor.setTransactionAttributeSource(source);
        interceptor.setBeanFactory(beanFactory);
        BeanFactoryTransactionAttributeSourceAdvisor advisor = new BeanFactoryTransactionAttributeSourceAdvisor();
        advisor.setTransactionAttributeSource(source);
        advisor.setAdvice(interceptor);
        return advisor;
    }
}
