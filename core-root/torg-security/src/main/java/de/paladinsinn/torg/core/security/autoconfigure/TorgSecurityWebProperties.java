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
    /** The default page size of the profile list (ADR-054). */
    public static final int DEFAULT_PAGE_SIZE = 25;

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

    /**
     * The page size of the profile list as long as the viewer selects none: 10, 25, 50, 75, 100, or 150. Another value
     * counts as 25. The history starts with 10 entries.
     */
    private int pageSize = DEFAULT_PAGE_SIZE;

    /** The section of the Discord link on the profile pages. */
    private DiscordLink discordLink = new DiscordLink();

    /** The switch between table and tiles of the profile list. */
    private ViewSwitch viewSwitch = new ViewSwitch();

    /** The API keys on the profile pages. */
    private ApiKeys apiKeys = new ApiKeys();

    /** The preferred notification channel on the profile pages. */
    private NotificationChannel notificationChannel = new NotificationChannel();

    /** The public visibility on the profile pages. */
    private PublicVisibility publicVisibility = new PublicVisibility();

    /** The preferred notification channel on the profile pages (ADR-055, ADR-064). */
    @Getter
    @Setter
    public static class NotificationChannel {
        /**
         * Whether the profile pages show the preferred notification channel; on by default. An application that sends
         * no notifications switches it off; the pages then keep the stored value.
         */
        private boolean enabled = true;
    }

    /** The public visibility on the profile pages (ADR-064). */
    @Getter
    @Setter
    public static class PublicVisibility {
        /**
         * Whether the profile pages show the public visibility; on by default. An application without public profiles
         * switches it off; the pages then keep the stored value.
         */
        private boolean enabled = true;
    }

    /** The API keys on the profile pages (ADR-064). */
    @Getter
    @Setter
    public static class ApiKeys {
        /**
         * Whether the profile pages offer the API keys; on by default. An application without a REST API switches them
         * off: the tab is missing, and the pages of the keys do not exist.
         */
        private boolean enabled = true;
    }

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
