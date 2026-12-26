/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import java.util.Objects;

/**
 * The settings of the shared profile pages (ADR-064), taken from {@code torg.security.web} by the auto-configuration.
 *
 * @param basePath      the base path of the pages, for example {@code /user-profile}; without a trailing slash.
 * @param layoutView    the view name of the template of the application that wraps a page in its layout; it takes
 *                      the parameter {@code page} ({@link UserProfilePage}) and calls
 *                      {@code @template.torg.user-profile.page(page = page)}.
 * @param loginPath     where "me" sends a caller without profile, for example
 *                      {@code /admin/oauth2/authorization/sso}.
 * @param apiKeyHeader  the HTTP header that carries an API key, for the hint on the page of a new key.
 * @param discordLinkCommand the command that the user sends to the bot with the one-time code, for example
 *                      {@code /link}.
 * @param pageSize      the size of a page of the profile list and of the history.
 */
public record UserProfileWebSettings(String basePath, String layoutView, String loginPath, String apiKeyHeader,
                                     String discordLinkCommand, int pageSize) {
    /** The default base path. */
    public static final String DEFAULT_BASE_PATH = "/user-profile";
    /** The default layout: a bare HTML page of {@code torg-security}. */
    public static final String DEFAULT_LAYOUT_VIEW = "torg/user-profile/standalone";

    /**
     * Validates the settings and strips a trailing slash of the base path.
     */
    public UserProfileWebSettings {
        Objects.requireNonNull(basePath, "basePath");
        Objects.requireNonNull(layoutView, "layoutView");
        Objects.requireNonNull(loginPath, "loginPath");
        Objects.requireNonNull(apiKeyHeader, "apiKeyHeader");
        Objects.requireNonNull(discordLinkCommand, "discordLinkCommand");
        if (basePath.endsWith("/")) {
            basePath = basePath.substring(0, basePath.length() - 1);
        }
        if (pageSize < 1) {
            throw new IllegalArgumentException("The page size of the profile pages must be positive: " + pageSize);
        }
    }
}
