/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration of the purge of closed user profiles ({@code dcis.profile-purge}, ADR-064): the DCIS deletes a closed
 * profile after its retention unless it is on retention hold, and pseudonymizes its DCIS data first (ADR-041). The same
 * run deletes the expired Discord link codes.
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Getter
@Setter
@ConfigurationProperties("dcis.profile-purge")
public class ProfilePurgeProperties {
    /** The default schedule: every day at 03:30 UTC. */
    public static final String DEFAULT_CRON = "0 30 3 * * *";

    /**
     * The switch of the scheduled purge. On by default, because the data protection concept requires the deletion
     * after the retention. Off: no profile is deleted, no expired link code is deleted, and both stay until the purge
     * is switched on again.
     */
    private boolean enabled = true;

    /** The schedule as Spring cron expression (second, minute, hour, day of month, month, day of week) in UTC. */
    private String cron = DEFAULT_CRON;
}
