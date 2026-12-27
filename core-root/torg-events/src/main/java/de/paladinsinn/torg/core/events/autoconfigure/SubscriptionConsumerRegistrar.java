/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import de.paladinsinn.torg.core.events.consumer.CloudEventConsumer;
import de.paladinsinn.torg.core.events.deadletter.DeadLetterConsumer;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;

import java.util.Objects;

/**
 * Registers one consumer bean per subscription (ADR-003). The bean has the name of the subscription, so Spring Cloud
 * Function binds it as {@code <name>-in-0}, the binding that the Helm chart configures. A {@code group} subscription
 * with {@code retry.enabled} gets a second bean, the dead letter consumer, named {@code <name>-dlq} and bound as
 * {@code <name>-dlq-in-0}. The bean names of the subscriptions therefore MUST NOT clash with other beans of the
 * application.
 */
public class SubscriptionConsumerRegistrar implements BeanDefinitionRegistryPostProcessor {
    /** The bean name of the {@link SubscriptionConsumerFactory}. */
    public static final String FACTORY = "torgEventsSubscriptionConsumerFactory";

    private final Environment environment;

    /**
     * Creates the registrar.
     *
     * @param environment the environment with {@code torg.events.subscriptions}
     */
    public SubscriptionConsumerRegistrar(final Environment environment) {
        this.environment = Objects.requireNonNull(environment, "environment");
    }

    @Override
    public void postProcessBeanDefinitionRegistry(final BeanDefinitionRegistry registry) {
        TorgEventsProperties properties = Binder.get(environment)
                .bind(TorgEventsProperties.PREFIX, TorgEventsProperties.class)
                .orElseGet(TorgEventsProperties::new);
        for (String name : properties.getSubscriptions().keySet()) {
            RootBeanDefinition definition = new RootBeanDefinition();
            definition.setTargetType(CloudEventConsumer.class);
            definition.setFactoryBeanName(FACTORY);
            definition.setFactoryMethodName("create");
            definition.getConstructorArgumentValues().addGenericArgumentValue(name);
            registry.registerBeanDefinition(name, definition);
            if (properties.getSubscriptions().get(name).deadLetterEnabled()) {
                RootBeanDefinition deadLetter = new RootBeanDefinition();
                deadLetter.setTargetType(DeadLetterConsumer.class);
                deadLetter.setFactoryBeanName(FACTORY);
                deadLetter.setFactoryMethodName("createDeadLetterConsumer");
                deadLetter.getConstructorArgumentValues().addGenericArgumentValue(name);
                registry.registerBeanDefinition(TorgEventsProperties.deadLetterFunction(name), deadLetter);
            }
        }
    }

    @Override
    public void postProcessBeanFactory(final ConfigurableListableBeanFactory beanFactory) {
        // Nothing to do: the definitions are complete.
    }
}
