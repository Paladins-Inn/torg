/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.List;

/**
 * SPI of a delivery channel (ADR-055). Each delivery channel classifies its own errors: {@link RetryLater} for a
 * temporary, {@link Rejected} for a permanent failure.
 */
public interface NotificationChannel {
    /** @return the name of the delivery channel for logs and metrics, such as {@code mail} */
    String name();

    /** @return the output format the delivery channel sends */
    OutputFormat format();

    /** @return whether the delivery channel can deliver to the destination */
    boolean accepts(Destination destination);

    /**
     * @param content     the notification rendered in {@link #format()}
     * @param destination an accepted destination
     * @param sender      the sender profile of the tenant
     * @param options     the channel options of the request; the delivery channel picks its own
     * @return the result of this attempt
     */
    DeliveryResult deliver(RenderedNotification content, Destination destination, SenderProfile sender,
                           List<ChannelOptions> options);
}
