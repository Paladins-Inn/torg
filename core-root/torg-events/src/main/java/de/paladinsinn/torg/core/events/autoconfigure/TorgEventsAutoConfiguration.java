/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import de.paladinsinn.torg.core.events.api.EventFilter;
import de.paladinsinn.torg.core.events.api.EventSender;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventMapper;
import de.paladinsinn.torg.core.events.consumer.ConsumerContextGuard;
import de.paladinsinn.torg.core.events.consumer.DeliveryMode;
import de.paladinsinn.torg.core.events.consumer.StreamOffsetCustomizer;
import de.paladinsinn.torg.core.events.publisher.BrokerEventSender;
import de.paladinsinn.torg.core.events.publisher.ExpirationHeaderInterceptor;
import de.paladinsinn.torg.core.events.publisher.LocalEventSender;
import de.paladinsinn.torg.core.events.publisher.SpringEventForwarder;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeScanner;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.stream.config.ListenerContainerCustomizer;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.integration.config.GlobalChannelInterceptor;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Wires the asynchronous events of ADR-003.
 *
 * <ul>
 *     <li>Always: the type registry of the classes with {@code @CloudEventType} in {@code torg.events.packages}.</li>
 *     <li>Without the broker: an {@link EventSender} that publishes local Spring events; nothing else.</li>
 *     <li>With the broker ({@link BrokerEventsCondition}): the CloudEvent mapper, the {@link BrokerEventSender}, the
 *     {@link SpringEventForwarder} (unless {@code torg.events.publisher.auto-forward=false}), one consumer bean per
 *     subscription, the dead letter consumer of each {@code group} subscription with {@code retry.enabled}, and the
 *     start offsets of the {@code broadcast} subscriptions. The start fails on an invalid
 *     configuration.</li>
 *     <li>With Spring Security: a {@link ConsumerContextGuard} that clears the {@code SecurityContext}.</li>
 * </ul>
 */
@AutoConfiguration(afterName = "org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration")
@EnableConfigurationProperties(TorgEventsProperties.class)
public class TorgEventsAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    CloudEventTypeRegistry torgEventTypeRegistry(final TorgEventsProperties properties) {
        return new CloudEventTypeRegistry(CloudEventTypeScanner.scan(properties.getPackages(),
                TorgEventsAutoConfiguration.class.getClassLoader()));
    }

    @Bean
    @ConditionalOnMissingBean
    @Conditional(BrokerEventsCondition.Local.class)
    EventSender torgLocalEventSender(final ApplicationEventPublisher publisher) {
        return new LocalEventSender(publisher);
    }

    /** The guard of the Spring Security context (constitution II). */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(SecurityContextHolder.class)
    static class SecurityContextGuardConfiguration {
        @Bean
        ConsumerContextGuard torgEventsSecurityContextGuard() {
            return SecurityContextHolder::clearContext;
        }
    }

    /** The broker part. */
    @Configuration(proxyBeanMethods = false)
    @Conditional(BrokerEventsCondition.class)
    static class BrokerConfiguration {

        @Bean
        static SubscriptionConsumerRegistrar torgEventsSubscriptionConsumerRegistrar(final Environment environment) {
            return new SubscriptionConsumerRegistrar(environment);
        }

        @Bean
        static BindingRetryCustomizer torgEventsBindingRetryCustomizer(final Environment environment) {
            return new BindingRetryCustomizer(environment);
        }

        @Bean
        CloudEventMapper torgCloudEventMapper(final TorgEventsProperties properties, final Environment environment,
                                              final ObjectProvider<JsonMapper> jsonMapper,
                                              final CloudEventTypeRegistry registry) {
            properties.validate(environment.getProperty("spring.application.name"));
            return new CloudEventMapper(jsonMapper.getIfAvailable(() -> JsonMapper.builder().build()), registry,
                    properties.effectiveSource(), Clock.systemUTC(), UUID::randomUUID);
        }

        @Bean
        @ConditionalOnMissingBean
        EventSender torgBrokerEventSender(final StreamBridge streamBridge, final CloudEventMapper mapper,
                                          final ObjectProvider<MeterRegistry> meters) {
            return new BrokerEventSender(streamBridge, mapper, meters.getIfAvailable(SimpleMeterRegistry::new));
        }

        @Bean
        @GlobalChannelInterceptor(patterns = BrokerEventSender.OUTPUT_BINDING)
        ExpirationHeaderInterceptor torgEventsExpirationHeaderInterceptor() {
            return new ExpirationHeaderInterceptor();
        }

        @Bean
        @ConditionalOnProperty(prefix = TorgEventsProperties.PREFIX + ".publisher", name = "auto-forward",
                havingValue = "true", matchIfMissing = true)
        SpringEventForwarder torgSpringEventForwarder(final CloudEventTypeRegistry registry,
                                                      final EventSender sender,
                                                      final TorgEventsProperties properties) {
            return new SpringEventForwarder(registry, sender, properties.getSystem());
        }

        @Bean(SubscriptionConsumerRegistrar.FACTORY)
        SubscriptionConsumerFactory torgEventsSubscriptionConsumerFactory(
                final TorgEventsProperties properties, final CloudEventMapper mapper,
                final CloudEventTypeRegistry registry, final ObjectProvider<EventFilter> filters,
                final ObjectProvider<ConsumerContextGuard> guards, final ApplicationEventPublisher publisher,
                final ObjectProvider<MeterRegistry> meters, final ObjectProvider<ConnectionFactory> connections,
                final Environment environment) {
            return new SubscriptionConsumerFactory(properties, mapper, registry, filters, guards, publisher,
                    meters.getIfAvailable(SimpleMeterRegistry::new), connections, environment);
        }

        @Bean
        ListenerContainerCustomizer<MessageListenerContainer> torgEventsStreamOffsetCustomizer(
                final TorgEventsProperties properties, final Environment environment) {
            String applicationName = environment.getProperty("spring.application.name");
            Map<String, String> offsets = new HashMap<>();
            properties.getSubscriptions().forEach((name, subscription) -> {
                if (subscription.getDelivery() == DeliveryMode.BROADCAST) {
                    offsets.put(subscription.effectiveQueue(name, applicationName), subscription.getStreamOffset());
                }
            });
            return new StreamOffsetCustomizer(offsets);
        }
    }
}
