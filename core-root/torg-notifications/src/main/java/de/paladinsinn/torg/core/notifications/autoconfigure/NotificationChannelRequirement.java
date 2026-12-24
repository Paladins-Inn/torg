/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.autoconfigure;

/**
 * The check of {@code torg.notifications.require-channel} (ADR-055): an application that needs notifications MUST NOT
 * start without a delivery channel.
 */
final class NotificationChannelRequirement {
    /** The message of the failed start; it names both switches of the delivery channels. */
    static final String MESSAGE = "torg.notifications.require-channel is true, but no notification delivery channel "
            + "is enabled: set torg.notifications.mail.enabled=true or torg.notifications.discord.enabled=true";

    /** The number of delivery channels that the check found. */
    private final long channels;

    /**
     * @param required {@code torg.notifications.require-channel}
     * @param channels the number of delivery channels in the context
     * @throws IllegalStateException if a channel is required and the context has none
     */
    NotificationChannelRequirement(boolean required, long channels) {
        if (required && channels == 0) {
            throw new IllegalStateException(MESSAGE);
        }
        this.channels = channels;
    }

    /** @return the number of delivery channels that the check found */
    long channels() {
        return channels;
    }
}
