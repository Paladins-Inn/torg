/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.Optional;
import java.util.UUID;

/**
 * The service provider interface through which the central listener of {@link UserNotificationRequested} learns how to
 * reach a user (ADR-055). The application implements it over its user profiles (for example the shared profiles of
 * {@code torg-security}, ADR-064), so {@code torg-notifications} stays free of any profile store.
 */
public interface UserContactResolver {
    /**
     * @param profileId the id of a user profile
     * @return the contact of an active profile, with its destinations in the order of its preferred notification
     *         channel; empty for an unknown or inactive profile
     */
    Optional<UserContact> contactOf(UUID profileId);
}
