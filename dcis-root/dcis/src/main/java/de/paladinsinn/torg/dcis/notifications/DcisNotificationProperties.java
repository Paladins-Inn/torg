/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration of the notifications of the DCIS ({@code dcis.notifications}, ADR-055, ADR-060). The delivery itself
 * is configured through {@code torg.notifications.*} and {@code spring.mail.*}.
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Getter
@Setter
@ConfigurationProperties("dcis.notifications")
public class DcisNotificationProperties {
    /** The default tenant of the notifications: the key of the sender profile {@code torg.notifications.tenants}. */
    public static final String DEFAULT_TENANT = "dcis";

    /**
     * The switch of the notifications. If {@code false}, the DCIS sends nothing and does not check the delivery
     * channels. If {@code true}, the start fails unless {@code torg.notifications.mail.enabled} or
     * {@code torg.notifications.discord.enabled} is {@code true}.
     */
    private boolean enabled;

    /**
     * The tenant of the notifications. Arbitrations belong to no faction, so all notifications of the DCIS use the
     * sender profile of this one tenant.
     */
    private String tenant = DEFAULT_TENANT;

    /**
     * The public base URL of the DCIS, such as {@code https://dcis.example.org}. The messages link to the arbitration
     * below it. Empty: the messages carry no link.
     */
    private String baseUrl = "";
}
