/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.registry;

import de.paladinsinn.torg.core.events.api.CloudEventType;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The registry of the event types of an application (ADR-003), built once at the start from the classes with
 * {@link CloudEventType}. It maps a class to its CloudEvent type and routing key for sending, and a CloudEvent type to
 * its class for receiving. It is immutable and thread-safe.
 *
 * <p>The start fails if a class has no annotation, if a CloudEvent type or a routing key does not follow the naming
 * rules, or if two classes claim the same CloudEvent type. Several classes MAY share a routing key: the versions of an
 * event do.</p>
 */
public final class CloudEventTypeRegistry {
    /**
     * de.paladinsinn.torg.&lt;system&gt;.&lt;area&gt;.&lt;event&gt;.v&lt;N&gt;. The repetition is possessive, so a long input needs neither
     * a deep stack nor backtracking; the look-ahead leaves the version at the end.
     */
    static final Pattern TYPE = Pattern.compile("de\\.paladinsinn\\.torg\\.[a-z0-9-]++\\.[a-z0-9-]++"
            + "(?:\\.(?!v[1-9][0-9]*+\\z)[a-z0-9-]++)++\\.v[1-9][0-9]*+");

    private final Map<String, EventTypeDescriptor> byType = new LinkedHashMap<>();
    private final Map<Class<?>, EventTypeDescriptor> byClass = new LinkedHashMap<>();

    /**
     * Builds the registry.
     *
     * @param classes the event classes, each with {@link CloudEventType}
     * @throws IllegalArgumentException if a class breaks a rule
     */
    public CloudEventTypeRegistry(final Collection<Class<?>> classes) {
        for (Class<?> javaType : Objects.requireNonNull(classes, "classes")) {
            CloudEventType annotation = javaType.getAnnotation(CloudEventType.class);
            if (annotation == null) {
                throw new IllegalArgumentException(javaType.getName() + " has no @CloudEventType.");
            }
            if (!TYPE.matcher(annotation.value()).matches()) {
                throw new IllegalArgumentException(javaType.getName() + ": CloudEvent type '" + annotation.value()
                        + "' does not follow de.paladinsinn.torg.<system>.<area>.<event>.v<N>.");
            }
            if (!RoutingKeyPattern.isValidRoutingKey(annotation.routingKey())) {
                throw new IllegalArgumentException(javaType.getName() + ": routing key '" + annotation.routingKey()
                        + "' does not follow <system>.<area>.<event>.");
            }
            EventTypeDescriptor descriptor =
                    new EventTypeDescriptor(javaType, annotation.value(), annotation.routingKey());
            EventTypeDescriptor previous = byType.putIfAbsent(descriptor.type(), descriptor);
            if (previous != null && previous.javaType() != javaType) {
                throw new IllegalArgumentException("CloudEvent type '" + descriptor.type() + "' is claimed by "
                        + previous.javaType().getName() + " and " + javaType.getName() + ".");
            }
            byClass.put(javaType, descriptor);
        }
    }

    /**
     * Finds the registration of a received CloudEvent type.
     *
     * @param type the CloudEvent type
     * @return the registration, or empty if the application does not know the type
     */
    public Optional<EventTypeDescriptor> byType(final String type) {
        return Optional.ofNullable(byType.get(type));
    }

    /**
     * Finds the registration of an event class.
     *
     * @param javaType the class of an event
     * @return the registration, or empty if the class is not registered
     */
    public Optional<EventTypeDescriptor> byClass(final Class<?> javaType) {
        return Optional.ofNullable(byClass.get(javaType));
    }

    /**
     * Returns all registrations in the order of registration.
     *
     * @return the registrations
     */
    public List<EventTypeDescriptor> all() {
        return List.copyOf(byType.values());
    }
}
