/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class as the Java form of one CloudEvent type (ADR-003). The type registry of {@code torg-events} finds the
 * annotated classes in the packages of {@code torg.events.packages} and uses the annotation in both directions: it
 * names the CloudEvent type and the routing key of a sent event, and it selects the class of a received event.
 *
 * <p>The class MUST be a concrete class (usually a record) that Jackson can write and read as JSON. It carries the full
 * state of the object it describes, but never credentials, contact data, or session ids.</p>
 *
 * <pre>{@code
 * @CloudEventType(value = "de.paladinsinn.torg.dcis.mission.created.v1", routingKey = "dcis.mission.created")
 * public record MissionCreatedV1(UUID id, String name, ...) implements CloudEventSubject { ... }
 * }</pre>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface CloudEventType {

    /**
     * Returns the CloudEvent type: de.paladinsinn.torg.&lt;system&gt;.&lt;area&gt;.&lt;event&gt;.v&lt;N&gt;.
     * Each type belongs to exactly one class.
     *
     * @return the CloudEvent type ({@code ce-type})
     */
    String value();

    /**
     * Returns the routing key: &lt;system&gt;.&lt;area&gt;.&lt;event&gt;, without version. All versions of an
     * event share the routing key, so the parallel versions of an incompatible change reach the same queues.
     *
     * @return the AMQP routing key of the event
     */
    String routingKey();
}
