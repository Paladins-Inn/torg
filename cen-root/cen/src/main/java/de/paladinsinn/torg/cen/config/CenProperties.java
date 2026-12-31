/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * The configuration of Core Earth News below {@code cen} (ADR-065).
 */
@Getter
@Setter
@ConfigurationProperties(CenProperties.PREFIX)
public class CenProperties {
    /** The prefix of the properties. */
    public static final String PREFIX = "cen";
    /** The default lifetime of an unedited draft in days. */
    public static final int DEFAULT_EXPIRY_DAYS = 30;
    /** The default retention of a source copy without article in days. */
    public static final int DEFAULT_RETENTION_DAYS = 90;
    /** The default largest number of ticker items. */
    public static final int DEFAULT_TICKER_SIZE = 20;

    /** The slugs of the factions of the DCIS, in the order of the lists of the editors; MUST contain {@code delphi-council}. */
    private List<String> factions = new ArrayList<>(List.of("delphi-council"));

    /** The drafts. */
    private Drafts drafts = new Drafts();

    /** The source copies. */
    private Sources sources = new Sources();

    /** The news ticker. */
    private Ticker ticker = new Ticker();

    /** The public base URL of the DCIS for the DCIS links. */
    private String dcisBaseUrl = "https://dcis.example.org";

    /** The public base URL of the Torg Codex for the check of the Torg Codex links. */
    private String codexBaseUrl = "https://codex.example.org";

    /**
     * The public base URL of CEN for the absolute addresses of the pages and images in the published events; empty if
     * not configured. While it is empty, the events {@code cen.article.released} and {@code cen.article.updated} are
     * not sent.
     */
    private String publicBaseUrl = "";

    /** The URL of the page with the state of the system for the footer; the footer has no link without one. */
    private String statusUrl = "";

    /** The drafts. */
    @Getter
    @Setter
    public static class Drafts {
        /** The lifetime of an unedited draft after its last change; drafts of decision points never expire. */
        private Duration expiry = Duration.ofDays(DEFAULT_EXPIRY_DAYS);
        /** The schedule of the expiry job (Spring cron expression). */
        private String expiryCron = "0 30 3 * * *";
    }

    /** The source copies. */
    @Getter
    @Setter
    public static class Sources {
        /** The retention of a source copy without article after its last event. */
        private Duration retention = Duration.ofDays(DEFAULT_RETENTION_DAYS);
    }

    /** The news ticker. */
    @Getter
    @Setter
    public static class Ticker {
        /** The largest number of ticker items. */
        private int size = DEFAULT_TICKER_SIZE;
    }
}
