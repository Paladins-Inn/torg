/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration of the shared profile pages ({@code torg.security.web}, ADR-064). The application secures the base
 * path itself and wraps the pages in its layout with the template named by {@code layout-view}.
 */
@Getter
@Setter
@ConfigurationProperties(TorgSecurityWebProperties.PREFIX)
public class TorgSecurityWebProperties {
    /** The prefix of the properties. */
    public static final String PREFIX = "torg.security.web";
    /** The default size of a page of the profile list and of the history. */
    public static final int DEFAULT_PAGE_SIZE = 20;

    /** Switches the profile pages on; needs {@code torg.security.enabled}. */
    private boolean enabled;

    /** The base path of the pages. */
    private String basePath = "/user-profile";

    /**
     * The view name of the template of the application that wraps a page in its layout: it takes the parameter
     * {@code page} and calls {@code @template.torg.user-profile.page(page = page)}. The default is a bare HTML page.
     */
    private String layoutView = "torg/user-profile/standalone";

    /** Where "me" sends a caller without profile: the start of the OpenID Connect login. */
    private String loginPath = "/oauth2/authorization/sso";

    /** The HTTP header of the API keys, for the hint on the page of a new key. */
    private String apiKeyHeader = "X-API-Key";

    /** The command that the user sends to the bot with the one-time code. */
    private String discordLinkCommand = "/link";

    /** The size of a page of the profile list and of the history. */
    private int pageSize = DEFAULT_PAGE_SIZE;

    /** The section of the Discord link on the profile pages. */
    private DiscordLink discordLink = new DiscordLink();

    /** The switch between table and tiles of the profile list. */
    private ViewSwitch viewSwitch = new ViewSwitch();

    /** The section of the Discord link on the profile pages (ADR-064). */
    @Getter
    @Setter
    public static class DiscordLink {
        /** Whether the profile pages offer the Discord link; on by default. */
        private boolean enabled = true;
    }

    /** The switch between table and tiles of the profile list (ADR-064). */
    @Getter
    @Setter
    public static class ViewSwitch {
        /** Whether the profile list offers the switch between table and tiles; off by default. */
        private boolean enabled;
    }
}
