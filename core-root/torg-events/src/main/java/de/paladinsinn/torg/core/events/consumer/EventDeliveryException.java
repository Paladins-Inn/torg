/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.consumer;

/**
 * A local listener failed on a received event of a {@code group} subscription (ADR-003). The binder rejects the
 * message without requeue, so the broker moves it to the dead letter queue of the subscription.
 *
 * <p>The message of the listener exception may contain personal data, and the container logs this exception. So the
 * exception carries no cause: its message names only the event id, the CloudEvent type, and the class of the failure,
 * and it copies the stack trace of the failure, which holds no messages.</p>
 */
public class EventDeliveryException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param eventId the {@code ce-id} of the event
     * @param type    the CloudEvent type of the event
     * @param failure the failure of the listener; only its class and its stack trace are kept
     */
    public EventDeliveryException(final String eventId, final String type, final Throwable failure) {
        super("Listener failed on event " + eventId + " of type " + type + ": " + failure.getClass().getName() + ".");
        setStackTrace(failure.getStackTrace());
    }

    /**
     * Creates the exception for an event that cannot be checked.
     *
     * @param eventId the {@code ce-id} of the event
     * @param type    the CloudEvent type of the event
     * @param reason  a short reason without event data
     */
    public EventDeliveryException(final String eventId, final String type, final String reason) {
        super("Event " + eventId + " of type " + type + " was not delivered: " + reason);
    }
}
