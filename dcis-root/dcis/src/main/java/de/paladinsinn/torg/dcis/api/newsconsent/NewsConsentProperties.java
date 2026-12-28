/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.newsconsent;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration of the consent to the naming of an operative in Core Earth News ({@code dcis.news-consent}, ADR-041).
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Getter
@Setter
@ConfigurationProperties("dcis.news-consent")
public class NewsConsentProperties {
    /** The repetition of the event of a changed consent. */
    private final Repeat repeat = new Repeat();
    /** The deletion of the evidences after their retention. */
    private final EvidenceDeletion evidenceDeletion = new EvidenceDeletion();

    /** How often and how long the event of a changed consent is sent again. */
    @Getter
    @Setter
    public static class Repeat {
        /** The switch of the job. Off: no event is sent again; the plans wait until the job is switched on again. */
        private boolean enabled = true;
        /** The time between two repetitions. */
        private Duration interval = Duration.parse("PT2H");
        /** How long the repetitions go on after the change. */
        private Duration duration = Duration.parse("PT24H");
        /** How often the job looks for due repetitions. */
        private Duration check = Duration.parse("PT5M");
    }

    /** When the evidences are deleted whose retention is over. */
    @Getter
    @Setter
    public static class EvidenceDeletion {
        /** The default schedule: every day at 03:45 UTC, after the purge of the closed user profiles. */
        public static final String DEFAULT_CRON = "0 45 3 * * *";
        /** The switch of the job. On by default, because the data protection concept requires the deletion. */
        private boolean enabled = true;
        /** The schedule as Spring cron expression (second, minute, hour, day, month, day of week) in UTC. */
        private String cron = DEFAULT_CRON;
    }
}
