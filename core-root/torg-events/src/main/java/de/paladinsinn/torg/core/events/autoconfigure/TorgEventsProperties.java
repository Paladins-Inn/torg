/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.autoconfigure;

import de.paladinsinn.torg.core.events.consumer.DeliveryMode;
import de.paladinsinn.torg.core.events.registry.RoutingKeyPattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Configuration of the asynchronous events ({@code torg.events}, ADR-003). The broker is used if
 * {@code torg.events.enabled} is {@code true}, or if it is not set and the profile {@code messaging} is active.
 * Otherwise every event stays local. The connection uses {@code spring.rabbitmq.*}; the Helm chart creates the
 * exchanges, queues, and bindings, so the application declares nothing.
 */
@Getter
@Setter
@ConfigurationProperties(TorgEventsProperties.PREFIX)
public class TorgEventsProperties {
    /** The prefix of the properties. */
    public static final String PREFIX = "torg.events";
    /** The profile that switches the broker on when {@code torg.events.enabled} is not set. */
    public static final String PROFILE = "messaging";
    /** The default retry delays of the dead letter handling: geometric from 5 s to 1 h. */
    public static final List<Duration> DEFAULT_RETRY_DELAYS = List.of(Duration.ofSeconds(5), Duration.ofSeconds(26),
            Duration.ofSeconds(135), Duration.ofSeconds(695), Duration.ofHours(1));

    /** The default wait of the dead letter component: for the confirm of the broker and before a message returns. */
    public static final Duration DEFAULT_BROKER_WAIT = Duration.ofSeconds(10);

    /** The default number of unacknowledged messages per consumer of a {@code group} subscription. */
    public static final int DEFAULT_GROUP_PREFETCH = 10;
    /** The default number of unacknowledged messages per consumer of a {@code broadcast} subscription. */
    public static final int DEFAULT_BROADCAST_PREFETCH = 100;
    /** The default start offset of a {@code broadcast} subscription: only new events. */
    public static final String DEFAULT_STREAM_OFFSET = "next";

    /** {@code first}, {@code last}, {@code next}, an offset, or an interval such as {@code 10m} or {@code 1D}. */
    private static final Pattern STREAM_OFFSET = Pattern.compile("first|last|next|[0-9]+|[0-9]+[YMDhms]");

    /** Possessive, so a long input needs neither a deep stack nor backtracking. */
    private static final Pattern NAME = Pattern.compile("[a-z0-9]++(?:-[a-z0-9]++)*+");

    /** Switches the broker on or off; if not set, the profile {@code messaging} decides. */
    private Boolean enabled;
    /** The name of the own system, the first word of its routing keys, for example {@code dcis}. */
    private String system;
    /** The CloudEvent source of the own events; {@code /<system>} if not set. */
    private String source;
    /** The topic exchange of the own events; {@code <system>.events} if not set. */
    private String exchange;
    /** The base packages that the type registry scans for {@code @CloudEventType}. */
    private List<String> packages = new ArrayList<>();
    /** The sending of the own events. */
    private Publisher publisher = new Publisher();
    /** The subscriptions by name; the name is a lower-case word with hyphens. */
    private Map<String, Subscription> subscriptions = new LinkedHashMap<>();

    /**
     * Returns the CloudEvent source.
     *
     * @return {@code source}, or {@code /<system>}
     */
    public String effectiveSource() {
        return isBlank(source) ? "/" + system : source.strip();
    }

    /**
     * Returns the exchange of the own events.
     *
     * @return {@code exchange}, or {@code <system>.events}
     */
    public String effectiveExchange() {
        return isBlank(exchange) ? system + ".events" : exchange.strip();
    }

    /**
     * Checks the configuration for the broker.
     *
     * @param applicationName {@code spring.application.name}, the default prefix of the queues
     * @throws IllegalStateException with every problem found
     */
    public void validate(final String applicationName) {
        List<String> problems = new ArrayList<>();
        if (isBlank(system) || !NAME.matcher(system).matches()) {
            problems.add(PREFIX + ".system must be a lower-case word with hyphens, for example 'dcis'.");
        }
        subscriptions.forEach((name, subscription) -> {
            subscription.validate(name, applicationName, problems);
            if (subscription.deadLetterEnabled() && subscriptions.containsKey(deadLetterFunction(name))) {
                problems.add(PREFIX + ".subscriptions." + deadLetterFunction(name) + " clashes with the dead letter "
                        + "consumer of the subscription '" + name + "'.");
            }
        });
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Invalid configuration of torg-events: " + String.join(" ", problems));
        }
    }

    /**
     * Returns the input binding of a subscription. The consumer function has the name of the subscription, so the
     * binding is {@code <name>-in-0}, as the Helm chart configures it.
     *
     * @param subscription the name of the subscription
     * @return {@code <name>-in-0}
     */
    public static String inputBinding(final String subscription) {
        return subscription + "-in-0";
    }

    /**
     * Returns the name of the dead letter consumer of a subscription with {@code retry.enabled}: the bean and the
     * function. A subscription MUST NOT have this name.
     *
     * @param subscription the name of the subscription
     * @return {@code <name>-dlq}
     */
    public static String deadLetterFunction(final String subscription) {
        return subscription + "-dlq";
    }

    /**
     * Returns the input binding of the dead letter consumer of a subscription.
     *
     * @param subscription the name of the subscription
     * @return {@code <name>-dlq-in-0}
     */
    public static String deadLetterBinding(final String subscription) {
        return deadLetterFunction(subscription) + "-in-0";
    }

    private static boolean isBlank(final String value) {
        return value == null || value.isBlank();
    }

    /** The sending of the own events ({@code torg.events.publisher}). */
    @Getter
    @Setter
    public static class Publisher {
        /**
         * Forwards the local Spring events of the own registered types to the broker after the commit. Without it,
         * only {@code EventSender} sends.
         */
        private boolean autoForward = true;
    }

    /** One subscription ({@code torg.events.subscriptions.<name>}). */
    @Getter
    @Setter
    public static class Subscription {
        /** The delivery mode: {@code group} (quorum queue) or {@code broadcast} (stream queue). */
        private DeliveryMode delivery = DeliveryMode.GROUP;
        /** The topic exchange of the sending system, for example {@code dcis.events}. */
        private String exchange;
        /** The queue to read; {@code <spring.application.name>.<name>} if not set. */
        private String queue;
        /**
         * Only {@code group}: the dead letter queue that the broker moves rejected messages to; {@code <queue>.dlq}
         * if not set. Read by the dead letter component.
         */
        private String deadLetterQueue;
        /**
         * The routing key patterns with {@code *} and {@code #}. The Helm chart binds the queue with exactly these
         * patterns, and the consumer applies them again.
         */
        private List<String> routingKeys = new ArrayList<>();
        /**
         * The number of unacknowledged messages per consumer; 10 for {@code group} and 100 for {@code broadcast} if
         * not set.
         */
        private Integer prefetch;
        /**
         * Only {@code broadcast}: the consumer argument {@code x-stream-offset} of a starting replica: {@code next}
         * (default, only new events), {@code first}, {@code last}, an offset, or an interval of RabbitMQ such as
         * {@code 10m} (the events of the last ten minutes).
         */
        private String streamOffset = DEFAULT_STREAM_OFFSET;
        /** The retries of the dead letter handling (only {@code group}). */
        private Retry retry = new Retry();

        /**
         * Returns the queue.
         *
         * @param name            the name of the subscription
         * @param applicationName {@code spring.application.name}
         * @return {@code queue}, or {@code <applicationName>.<name>}
         */
        public String effectiveQueue(final String name, final String applicationName) {
            return isBlank(queue) ? applicationName + "." + name : queue.strip();
        }

        /**
         * Returns the prefetch.
         *
         * @return {@code prefetch}, or the default of the delivery mode
         */
        public int effectivePrefetch() {
            if (prefetch != null) {
                return prefetch;
            }
            return delivery == DeliveryMode.BROADCAST ? DEFAULT_BROADCAST_PREFETCH : DEFAULT_GROUP_PREFETCH;
        }

        /**
         * Returns the dead letter queue.
         *
         * @param name            the name of the subscription
         * @param applicationName {@code spring.application.name}
         * @return {@code dead-letter-queue}, or {@code <queue>.dlq}
         */
        public String effectiveDeadLetterQueue(final String name, final String applicationName) {
            return isBlank(deadLetterQueue) ? effectiveQueue(name, applicationName) + ".dlq" : deadLetterQueue.strip();
        }

        /**
         * Returns the names of the queues of a {@code group} subscription that a message can come back through: the
         * queue, the parking queue, the dead letter queue, and the retry queues. A message that arrives with one of
         * them as routing key was retried or replayed.
         *
         * @param name            the name of the subscription
         * @param applicationName {@code spring.application.name}
         * @return the names, or none for a {@code broadcast} subscription
         */
        public Set<String> internalRoutingKeys(final String name, final String applicationName) {
            if (delivery != DeliveryMode.GROUP) {
                return Set.of();
            }
            String queueName = effectiveQueue(name, applicationName);
            Set<String> keys = new LinkedHashSet<>();
            keys.add(queueName);
            keys.add(retry.effectiveParkingQueue(queueName));
            keys.add(effectiveDeadLetterQueue(name, applicationName));
            for (int attempt = 1; attempt <= retry.getDelays().size(); attempt++) {
                keys.add(retry.effectiveQueuePrefix(queueName) + attempt);
            }
            return keys;
        }

        /**
         * Tells whether the dead letter component reads the dead letter queue of this subscription.
         *
         * @return {@code true} for a {@code group} subscription with {@code retry.enabled}
         */
        public boolean deadLetterEnabled() {
            return delivery == DeliveryMode.GROUP && retry.isEnabled();
        }

        /**
         * Returns the compiled routing key patterns.
         *
         * @return the patterns
         * @throws IllegalArgumentException if a pattern is invalid
         */
        public List<RoutingKeyPattern> patterns() {
            return routingKeys.stream().map(String::strip).map(RoutingKeyPattern::new).toList();
        }

        void validate(final String name, final String applicationName, final List<String> problems) {
            String path = PREFIX + ".subscriptions." + name;
            if (!NAME.matcher(name).matches()) {
                problems.add(path + ": the name must be a lower-case word with hyphens.");
            }
            if (isBlank(exchange)) {
                problems.add(path + ".exchange is missing.");
            }
            if (isBlank(queue) && isBlank(applicationName)) {
                problems.add(path + ".queue is missing and spring.application.name is not set.");
            }
            if (routingKeys.isEmpty()) {
                problems.add(path + ".routing-keys is empty.");
            }
            try {
                patterns();
            } catch (IllegalArgumentException exception) {
                problems.add(path + ".routing-keys: " + exception.getMessage());
            }
            if (effectivePrefetch() < 1) {
                problems.add(path + ".prefetch must be at least 1.");
            }
            if (streamOffset == null || !STREAM_OFFSET.matcher(streamOffset).matches()) {
                problems.add(path + ".stream-offset must be first, last, next, an offset, or an interval like 10m.");
            }
            if (retry.getDelays().isEmpty() || retry.getDelays().stream().anyMatch(delay -> !delay.isPositive())) {
                problems.add(path + ".retry.delays must hold at least one positive duration.");
            }
            if (!retry.getRequeueDelay().isPositive() || !retry.getConfirmTimeout().isPositive()) {
                problems.add(path + ".retry.requeue-delay and retry.confirm-timeout must be positive durations.");
            }
        }
    }

    /**
     * The retries of the dead letter handling ({@code torg.events.subscriptions.<name>.retry}), only for
     * {@code group}. The Helm chart creates the direct exchange {@code exchange}, one retry queue
     * {@code <queue-prefix><n>} per delay with the delay as its message TTL and the queue of the subscription as its
     * dead letter target, and the parking queue.
     */
    @Getter
    @Setter
    public static class Retry {
        /** Switches the dead letter component on for the subscription. */
        private boolean enabled;
        /** The direct exchange of the retry queues; {@code <queue>.retry} if not set. */
        private String exchange;
        /** The prefix of the retry queues and their routing keys; {@code <queue>.retry.} if not set. */
        private String queuePrefix;
        /** The delays of the retries in order; the default is 5 s, 26 s, 2 min 15 s, 11 min 35 s, and 1 h. */
        private List<Duration> delays = new ArrayList<>(DEFAULT_RETRY_DELAYS);
        /** The parking queue of messages that failed after the last retry; {@code <queue>.parked} if not set. */
        private String parkingQueue;
        /**
         * The routing key of the parking queue on the retry exchange; the parking queue name if not set.
         */
        private String parkingRoutingKey;
        /**
         * How long the dead letter component waits before it returns a message to the dead letter queue after the
         * broker did not take the republished message; 10 s if not set.
         */
        private Duration requeueDelay = DEFAULT_BROKER_WAIT;
        /** How long the dead letter component waits for the confirm of the broker; 10 s if not set. */
        private Duration confirmTimeout = DEFAULT_BROKER_WAIT;

        /**
         * Returns the retry exchange.
         *
         * @param queue the effective queue of the subscription
         * @return {@code exchange}, or {@code <queue>.retry}
         */
        public String effectiveExchange(final String queue) {
            return isBlank(exchange) ? queue + ".retry" : exchange.strip();
        }

        /**
         * Returns the prefix of the retry queues.
         *
         * @param queue the effective queue of the subscription
         * @return {@code queue-prefix}, or {@code <queue>.retry.}
         */
        public String effectiveQueuePrefix(final String queue) {
            return isBlank(queuePrefix) ? queue + ".retry." : queuePrefix.strip();
        }

        /**
         * Returns the parking queue.
         *
         * @param queue the effective queue of the subscription
         * @return {@code parking-queue}, or {@code <queue>.parked}
         */
        public String effectiveParkingQueue(final String queue) {
            return isBlank(parkingQueue) ? queue + ".parked" : parkingQueue.strip();
        }

        /**
         * Returns the routing key of the parking queue on the retry exchange.
         *
         * @param queue the effective queue of the subscription
         * @return {@code parking-routing-key}, or the parking queue
         */
        public String effectiveParkingRoutingKey(final String queue) {
            return isBlank(parkingRoutingKey) ? effectiveParkingQueue(queue) : parkingRoutingKey.strip();
        }
    }
}
