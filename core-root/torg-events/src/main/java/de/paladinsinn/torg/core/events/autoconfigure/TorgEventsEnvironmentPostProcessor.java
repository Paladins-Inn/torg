/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import de.paladinsinn.torg.core.events.publisher.BrokerEventSender;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Derives the Spring Cloud Stream bindings from {@code torg.events} when the broker is used (ADR-003), so an
 * application configures only {@code torg.events}. It follows the cluster manual: the application declares nothing.
 *
 * <ul>
 *     <li>The output binding {@code torgEvents-out} writes to the own exchange; the routing key comes from the header
 *     {@code torg-routing-key}.</li>
 *     <li>Each subscription {@code <name>} gets the consumer function {@code <name>} and the input binding
 *     {@code <name>-in-0} on its queue, without in-memory retries
 *     ({@code max-attempts: 2} with {@code default-retryable: false}) and with {@code requeue-rejected: false} and
 *     {@code republish-to-dlq: false}, so the binder rejects a failed message without requeue and the broker moves it
 *     from the quorum queue to its dead letter queue.</li>
 *     <li>A {@code group} subscription with {@code retry.enabled} also gets the consumer function
 *     {@code <name>-dlq} and the input binding {@code <name>-dlq-in-0} on its dead letter queue, with manual
 *     acknowledgement, a prefetch of 1, and without in-memory retries.</li>
 *     <li>The function names are added to {@code spring.cloud.function.definition} and the output binding to
 *     {@code spring.cloud.stream.output-bindings}, after the values of the application.</li>
 * </ul>
 *
 * <p>The derived properties have the lowest precedence, so an application can override each of them. Only the two
 * merged lists take precedence, because they contain the values of the application.</p>
 */
public class TorgEventsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
    /** The property source with the derived bindings. */
    public static final String DEFAULTS = "torgEventsBindings";
    /** The property source with the merged function and output binding lists. */
    public static final String MERGED = "torgEventsMergedBindings";

    private static final String FUNCTION_DEFINITION = "spring.cloud.function.definition";
    private static final String OUTPUT_BINDINGS = "spring.cloud.stream.output-bindings";
    private static final String BINDINGS = "spring.cloud.stream.bindings.";
    private static final String RABBIT_BINDINGS = "spring.cloud.stream.rabbit.bindings.";

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {
        if (!BrokerEventsCondition.brokerEnabled(environment)) {
            return;
        }
        TorgEventsProperties properties = Binder.get(environment)
                .bind(TorgEventsProperties.PREFIX, TorgEventsProperties.class)
                .orElseGet(TorgEventsProperties::new);
        String applicationName = environment.getProperty("spring.application.name");
        Map<String, Object> defaults = new LinkedHashMap<>();
        Map<String, Object> merged = new LinkedHashMap<>();
        defaults.put("spring.rabbitmq.dynamic", "false");

        if (properties.getSystem() != null && !properties.getSystem().isBlank()) {
            String out = BrokerEventSender.OUTPUT_BINDING;
            defaults.put(BINDINGS + out + ".destination", properties.effectiveExchange());
            defaults.put(BINDINGS + out + ".content-type", "application/json");
            defaults.put(RABBIT_BINDINGS + out + ".producer.declare-exchange", "false");
            defaults.put(RABBIT_BINDINGS + out + ".producer.routing-key-expression", "headers['torg-routing-key']");
            merged.put(OUTPUT_BINDINGS, append(environment.getProperty(OUTPUT_BINDINGS), out));
        }

        String functions = environment.getProperty(FUNCTION_DEFINITION);
        for (Map.Entry<String, TorgEventsProperties.Subscription> entry : properties.getSubscriptions().entrySet()) {
            String function = entry.getKey();
            TorgEventsProperties.Subscription subscription = entry.getValue();
            String in = TorgEventsProperties.inputBinding(function);
            defaults.put(BINDINGS + in + ".destination", subscription.getExchange());
            defaults.put(BINDINGS + in + ".group", subscription.effectiveQueue(entry.getKey(), applicationName));
            // More than one attempt selects the rejecting recoverer of the binder. With one attempt the binder would
            // acknowledge a failed message. BindingRetryCustomizer makes no exception retryable, so the binder makes
            // no second attempt in memory.
            defaults.put(BINDINGS + in + ".consumer.max-attempts", "2");
            defaults.put(BINDINGS + in + ".consumer.default-retryable", "false");
            String consumer = RABBIT_BINDINGS + in + ".consumer.";
            defaults.put(consumer + "bind-queue", "false");
            defaults.put(consumer + "declare-exchange", "false");
            defaults.put(consumer + "queue-name-group-only", "true");
            defaults.put(consumer + "auto-bind-dlq", "false");
            defaults.put(consumer + "requeue-rejected", "false");
            // Republishing needs the dead letter exchange of the binder; without it the binder acknowledges.
            defaults.put(consumer + "republish-to-dlq", "false");
            defaults.put(consumer + "prefetch", String.valueOf(subscription.effectivePrefetch()));
            functions = append(functions, function);
            if (subscription.deadLetterEnabled()) {
                functions = append(functions, TorgEventsProperties.deadLetterFunction(function));
                addDeadLetterBinding(defaults, function,
                        subscription.effectiveDeadLetterQueue(entry.getKey(), applicationName));
            }
        }
        if (!properties.getSubscriptions().isEmpty()) {
            merged.put(FUNCTION_DEFINITION, functions);
        }
        environment.getPropertySources().addLast(new MapPropertySource(DEFAULTS, defaults));
        if (!merged.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource(MERGED, merged));
        }
    }

    /**
     * The input binding of the dead letter consumer: it reads the dead letter queue as its own group, acknowledges
     * by hand (the consumer returns a message to the queue if the broker does not take the retry), makes no attempts
     * in memory, and declares and binds nothing.
     */
    private static void addDeadLetterBinding(final Map<String, Object> defaults, final String subscription,
                                             final String deadLetterQueue) {
        String in = TorgEventsProperties.deadLetterBinding(subscription);
        defaults.put(BINDINGS + in + ".destination", deadLetterQueue);
        defaults.put(BINDINGS + in + ".group", deadLetterQueue);
        defaults.put(BINDINGS + in + ".consumer.max-attempts", "1");
        String consumer = RABBIT_BINDINGS + in + ".consumer.";
        defaults.put(consumer + "bind-queue", "false");
        defaults.put(consumer + "declare-exchange", "false");
        defaults.put(consumer + "queue-name-group-only", "true");
        defaults.put(consumer + "auto-bind-dlq", "false");
        defaults.put(consumer + "acknowledge-mode", "MANUAL");
        defaults.put(consumer + "prefetch", "1");
    }

    private static String append(final String list, final String value) {
        if (list == null || list.isBlank()) {
            return value;
        }
        for (String element : list.split("[;,]")) {
            if (element.strip().equals(value)) {
                return list;
            }
        }
        String separator = list.contains(";") || !list.contains(",") ? ";" : ",";
        return list + separator + value;
    }
}
