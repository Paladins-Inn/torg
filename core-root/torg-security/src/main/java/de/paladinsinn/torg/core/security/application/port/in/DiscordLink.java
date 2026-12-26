/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.domain.UserProfile;

import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: the link of a Discord account to a user profile (ADR-064). The profile page shows a one-time code; the
 * user sends {@code /link} with the code to the bot of the application, which confirms the code with the Discord user id. The
 * Discord id is unique: one account links to one profile.
 */
public interface DiscordLink {
    /**
     * Issues a new code; it replaces the older codes of the profile.
     *
     * @param profileId the id of the own, active profile.
     * @param caller    the owner.
     * @return the code and its expiry.
     * @throws ProfileNotFoundException     if the profile does not exist or the caller may not see it.
     * @throws ProfileAccessDeniedException if the caller does not own the profile or the profile is not active.
     */
    IssuedLinkCode issueCode(UUID profileId, SecurityCaller caller);

    /**
     * Confirms a code from the bot and links the Discord account; the code is used up.
     *
     * @param code          the code that the user sent.
     * @param discordUserId the verified Discord user id of the sender.
     * @return the id of the linked profile.
     * @throws LinkCodeInvalidException if the code or the Discord id is malformed, unknown, used, or expired, or the
     *                                  profile is not active.
     * @throws DiscordIdTakenException  if the Discord account is linked to another profile.
     */
    UUID confirm(String code, String discordUserId);

    /**
     * @param profileId the id of the profile.
     * @param caller    the owner or an admin.
     * @return the profile without Discord link.
     * @throws ProfileNotFoundException if the profile does not exist or the caller may not see it.
     */
    UserProfile unlink(UUID profileId, SecurityCaller caller);

    /**
     * @param discordUserId the Discord user id of a bot request.
     * @return the active profile linked to the Discord account; empty if none.
     */
    Optional<UserProfile> findProfile(String discordUserId);
}
