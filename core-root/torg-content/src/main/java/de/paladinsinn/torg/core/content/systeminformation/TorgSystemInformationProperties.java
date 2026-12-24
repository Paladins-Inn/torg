/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/** Configuration of the shared system information ({@code torg.system-information}, ADR-059). */
@Getter
@Setter
@ConfigurationProperties(TorgSystemInformationProperties.PREFIX)
public class TorgSystemInformationProperties {
    /** The prefix of the properties. */
    public static final String PREFIX = "torg.system-information";
    /** The longest time the bar of a pod may show a stale message (ADR-059). */
    public static final Duration MAX_CACHE_TTL = Duration.ofSeconds(60);
    /** The default time to live of the memo of the bar. */
    public static final Duration DEFAULT_CACHE_TTL = Duration.ofSeconds(30);

    /**
     * Switches the function on. An application that enables it MUST include the changelog
     * {@code db/changelog/torg-system-information/torg-system-information.changelog.yaml} in its schema master.
     */
    private boolean enabled;

    /** The base path of the REST API (relative to the context path); applications secure it themselves as well. */
    private String apiPath = "/api/system-information";

    /** The authority that maintains the system information, for example {@code ROLE_ADMIN}. */
    private String adminAuthority = "ROLE_ADMIN";

    /** The language codes of the texts; the default language is always one of them. */
    private List<String> languages = List.of("en", "de", "fr", "es");

    /** The language whose text is required and shown when the language of the visitor has no text. */
    private String defaultLanguage = "en";

    /** The maximum length of one text in characters. */
    private int maxTextLength = SystemInformationPolicy.DEFAULT_MAX_LENGTH;

    /** How long a pod keeps the current message for the bar: more than zero and at most 60 seconds. */
    private Duration cacheTtl = DEFAULT_CACHE_TTL;
}
