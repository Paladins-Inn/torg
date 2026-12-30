/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.cloudevents;

/**
 * The message headers of the CloudEvents of {@code torg-events} (ADR-003). The events use the binary content mode: the
 * data is the JSON body, and each context attribute is a header with the prefix {@code ce-}, as Spring Cloud Function
 * writes them. The data content type is the header {@code contentType} ({@code application/json}).
 */
public final class CloudEventHeaders {
    /** The CloudEvents specification version; always {@value #SPEC_VERSION_1_0}. */
    public static final String SPEC_VERSION = "ce-specversion";
    /** The supported specification version. */
    public static final String SPEC_VERSION_1_0 = "1.0";
    /** The unique id of the event (a random UUID). */
    public static final String ID = "ce-id";
    /** The sending system, for example {@code /dcis}. */
    public static final String SOURCE = "ce-source";
    /** The CloudEvent type. */
    public static final String TYPE = "ce-type";
    /** The id of the object of the event (optional). */
    public static final String SUBJECT = "ce-subject";
    /** The time of sending, ISO 8601 in UTC (optional on receipt). */
    public static final String TIME = "ce-time";
    /** The content type of the data, the Spring Cloud Stream header. */
    public static final String CONTENT_TYPE = "contentType";
    /** The JSON content type of the data. */
    public static final String JSON = "application/json";
    /** The routing key that the producer binding reads with {@code headers['torg-routing-key']}. */
    public static final String ROUTING_KEY = "torg-routing-key";
    /**
     * The time to live of the message in milliseconds as a string. The interceptor of the output binding moves it into
     * {@value #AMQP_EXPIRATION}. The mapper cannot write that header itself: Spring Cloud Function takes any header
     * with the prefix {@code amqp} for the target protocol AMQP and would then rename the {@code ce-*} headers to
     * {@code cloudEvents:*}.
     */
    public static final String EXPIRATION = "torg-expiration";
    /** The header that the header mapper of Spring AMQP writes into the AMQP property {@code expiration}. */
    public static final String AMQP_EXPIRATION = "amqp_expiration";
    /** The routing key that the broker delivered the message with (Spring AMQP). */
    public static final String RECEIVED_ROUTING_KEY = "amqp_receivedRoutingKey";
    /**
     * The number of retries the dead letter handling has already made: absent on the first delivery, then 1 to the
     * number of retry delays. Reserved for the dead letter component; the publisher never sets it.
     */
    public static final String RETRY_COUNT = "torg-retry-count";

    private CloudEventHeaders() {
    }
}
