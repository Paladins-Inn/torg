/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.cloud.stream.binder.ConsumerProperties;
import org.springframework.cloud.stream.config.BindingProperties;
import org.springframework.cloud.stream.config.BindingServiceProperties;
import org.springframework.core.env.Environment;

import java.util.Objects;

/**
 * Stops the in-memory retry of the input bindings of the subscriptions (ADR-003). A failed message must reach the dead
 * letter queue after one call of the listener. Spring Cloud Stream 5.1 makes {@code max-attempts: 2} an in-memory
 * retry after 1 s, because it ignores {@code default-retryable: false}, and the property {@code retryable-exceptions}
 * cannot name a class with capital letters. So this post processor excludes {@link Throwable}, that is, every
 * exception, from the retry of the binding properties of {@code torg-events}.
 *
 * <p>It changes only the bindings {@code <name>-in-0} of the subscriptions. The alternative, a retry template
 * {@code @StreamRetryTemplate}, would become the default retry of every other binding of the application. Other
 * bindings keep the retry behaviour of the binder.</p>
 */
public class BindingRetryCustomizer implements BeanPostProcessor {
    private final Environment environment;

    /**
     * Creates the post processor.
     *
     * @param environment the environment with {@code torg.events.subscriptions}
     */
    public BindingRetryCustomizer(final Environment environment) {
        this.environment = Objects.requireNonNull(environment, "environment");
    }

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {
        if (bean instanceof BindingServiceProperties bindings) {
            TorgEventsProperties properties = Binder.get(environment)
                    .bind(TorgEventsProperties.PREFIX, TorgEventsProperties.class)
                    .orElseGet(TorgEventsProperties::new);
            for (String subscription : properties.getSubscriptions().keySet()) {
                BindingProperties binding = bindings.getBindingProperties(
                        TorgEventsProperties.inputBinding(subscription));
                if (binding.getConsumer() == null) {
                    binding.setConsumer(new ConsumerProperties());
                }
                binding.getConsumer().getRetryableExceptions().put(Throwable.class, false);
            }
        }
        return bean;
    }
}
