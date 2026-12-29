/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.application.paging.PageSize;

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
 * @param pageSize      the page size of the profile list without a choice of the viewer.
 * @param discordLink   whether the pages offer the Discord link.
 * @param driveThruKey  whether the pages offer the DriveThruRPG API key of the owner.
 * @param viewSwitch    whether the profile list offers the switch between table and tiles.
 * @param apiKeys       whether the pages offer the API keys of the profiles.
 * @param notificationChannel whether the pages show the preferred notification channel and offer its choice.
 * @param publicVisibility whether the pages show the public visibility of a profile and offer its choice.
 */
public record UserProfileWebSettings(String basePath, String layoutView, String loginPath, String apiKeyHeader,
                                     String discordLinkCommand, int pageSize, boolean discordLink,
                                     boolean driveThruKey, boolean viewSwitch, boolean apiKeys,
                                     boolean notificationChannel, boolean publicVisibility) {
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

    /**
     * @return the page size of the profile list without a choice of the viewer: {@link #pageSize()} if it is a
     *         selectable page size (ADR-054), else {@link PageSize#LIST}.
     */
    public PageSize listPageSize() {
        return PageSize.of(String.valueOf(pageSize)).orElse(PageSize.LIST);
    }

    /**
     * Settings with the preferred notification channel and the public visibility.
     *
     * @param basePath           the base path of the pages.
     * @param layoutView         the view name of the layout template of the application.
     * @param loginPath          where "me" sends a caller without profile.
     * @param apiKeyHeader       the HTTP header that carries an API key.
     * @param discordLinkCommand the command that the user sends to the bot with the one-time code.
     * @param pageSize           the page size of the profile list without a choice of the viewer.
     * @param discordLink        whether the pages offer the Discord link.
     * @param driveThruKey       whether the pages offer the DriveThruRPG API key of the owner.
     * @param viewSwitch         whether the profile list offers the switch between table and tiles.
     * @param apiKeys            whether the pages offer the API keys of the profiles.
     */
    @SuppressWarnings("java:S107") // the settings of the pages
    public UserProfileWebSettings(final String basePath, final String layoutView, final String loginPath,
                                  final String apiKeyHeader, final String discordLinkCommand, final int pageSize,
                                  final boolean discordLink, final boolean driveThruKey, final boolean viewSwitch,
                                  final boolean apiKeys) {
        this(basePath, layoutView, loginPath, apiKeyHeader, discordLinkCommand, pageSize, discordLink, driveThruKey,
                viewSwitch, apiKeys, true, true);
    }

    /**
     * Settings with the API keys of the profiles.
     *
     * @param basePath           the base path of the pages.
     * @param layoutView         the view name of the layout template of the application.
     * @param loginPath          where "me" sends a caller without profile.
     * @param apiKeyHeader       the HTTP header that carries an API key.
     * @param discordLinkCommand the command that the user sends to the bot with the one-time code.
     * @param pageSize           the page size of the profile list without a choice of the viewer.
     * @param discordLink        whether the pages offer the Discord link.
     * @param driveThruKey       whether the pages offer the DriveThruRPG API key of the owner.
     * @param viewSwitch         whether the profile list offers the switch between table and tiles.
     */
    @SuppressWarnings("java:S107") // the settings of the pages
    public UserProfileWebSettings(final String basePath, final String layoutView, final String loginPath,
                                  final String apiKeyHeader, final String discordLinkCommand, final int pageSize,
                                  final boolean discordLink, final boolean driveThruKey, final boolean viewSwitch) {
        this(basePath, layoutView, loginPath, apiKeyHeader, discordLinkCommand, pageSize, discordLink, driveThruKey,
                viewSwitch, true);
    }

    /**
     * Settings with the Discord link and the DriveThruRPG API key.
     *
     * @param basePath           the base path of the pages.
     * @param layoutView         the view name of the layout template of the application.
     * @param loginPath          where "me" sends a caller without profile.
     * @param apiKeyHeader       the HTTP header that carries an API key.
     * @param discordLinkCommand the command that the user sends to the bot with the one-time code.
     * @param pageSize           the page size of the profile list without a choice of the viewer.
     */
    public UserProfileWebSettings(final String basePath, final String layoutView, final String loginPath,
                                  final String apiKeyHeader, final String discordLinkCommand, final int pageSize) {
        this(basePath, layoutView, loginPath, apiKeyHeader, discordLinkCommand, pageSize, true, true);
    }

    /**
     * Settings without the view switch of the profile list.
     *
     * @param basePath           the base path of the pages.
     * @param layoutView         the view name of the layout template of the application.
     * @param loginPath          where "me" sends a caller without profile.
     * @param apiKeyHeader       the HTTP header that carries an API key.
     * @param discordLinkCommand the command that the user sends to the bot with the one-time code.
     * @param pageSize           the page size of the profile list without a choice of the viewer.
     * @param discordLink        whether the pages offer the Discord link.
     * @param driveThruKey       whether the pages offer the DriveThruRPG API key of the owner.
     */
    @SuppressWarnings("java:S107") // the settings of the pages
    public UserProfileWebSettings(final String basePath, final String layoutView, final String loginPath,
                                  final String apiKeyHeader, final String discordLinkCommand, final int pageSize,
                                  final boolean discordLink, final boolean driveThruKey) {
        this(basePath, layoutView, loginPath, apiKeyHeader, discordLinkCommand, pageSize, discordLink, driveThruKey,
                false);
    }
}
