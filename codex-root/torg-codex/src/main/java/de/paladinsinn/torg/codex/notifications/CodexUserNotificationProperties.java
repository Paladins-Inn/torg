/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.notifications;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The configuration of the notifications of the Torg Codex to users by Discord direct message and email (ADR-055).
 * They are off by default; the in-app notifications of the sessions (ADR-024) do not depend on them.
 *
 * @author klenkes74
 * @since 3.2.0
 */
@Getter
@Setter
@ConfigurationProperties("torg.codex.user-notifications")
public class CodexUserNotificationProperties {
    /** The tenant of the Torg Codex, which selects the sender profile {@code torg.notifications.tenants.<tenant>}. */
    public static final String DEFAULT_TENANT = "codex";

    /** Whether the Torg Codex notifies users by Discord direct message and email. */
    private boolean enabled;

    /** The tenant, which selects the sender profile. */
    private String tenant = DEFAULT_TENANT;

    /** The public address of the Torg Codex; the messages link to the sign-in below it. Empty: no link. */
    private String baseUrl = "";
}
