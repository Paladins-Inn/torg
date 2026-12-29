/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.application.message.ActionToasts;
import de.paladinsinn.torg.core.application.message.ToastTexts;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileChanged;
import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import de.paladinsinn.torg.core.security.security.CurrentProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Turns the events of the user profiles into toasts for the user who acted (ADR-024, ADR-064): the one place that maps
 * the kind of a change to a fixed code. It ignores changes of the system and
 * of other users. The texts come from the bundles of the shared profile pages, so
 * every application shows the same ones.
 */
@RequiredArgsConstructor
public class UserProfileToastListener implements ToastTexts {
    /** The start of every code of this module. */
    static final String PREFIX = "user-profile.";
    /** The code of a closed account. */
    static final String CLOSED = "closed";
    /** The codes of the changes; a change without a code, for example the creation at a login, shows nothing. */
    static final Map<ProfileHistoryType, String> CHANGES = Map.ofEntries(
            Map.entry(ProfileHistoryType.MODIFIED, "profile-saved"),
            Map.entry(ProfileHistoryType.DRIVETHRU_KEY_SET, "drivethrurpg-key-saved"),
            Map.entry(ProfileHistoryType.DRIVETHRU_KEY_REMOVED, "drivethrurpg-key-removed"),
            Map.entry(ProfileHistoryType.DISCORD_UNLINKED, "discord-unlinked"),
            Map.entry(ProfileHistoryType.LOCKED, "locked"), Map.entry(ProfileHistoryType.UNLOCKED, "unlocked"),
            Map.entry(ProfileHistoryType.RESTORED, "restored"),
            Map.entry(ProfileHistoryType.RETENTION_HOLD_SET, "hold-set"),
            Map.entry(ProfileHistoryType.RETENTION_HOLD_RELEASED, "hold-released"),
            Map.entry(ProfileHistoryType.NOTE, "history-entry-added"),
            Map.entry(ProfileHistoryType.API_KEY_CREATED, "api-key-created"),
            Map.entry(ProfileHistoryType.API_KEY_CHANGED, "api-key-saved"),
            Map.entry(ProfileHistoryType.API_KEY_REVOKED, "api-key-revoked"));
    /** The codes of the changes of the roles by a user; the synchronisations show nothing. */
    static final Map<RoleChangeCause, String> ROLES = Map.of(RoleChangeCause.CHANGED, "roles-saved",
            RoleChangeCause.RESIGNED, "role-resigned", RoleChangeCause.RELOADED, "roles-reloaded");

    private final Consumer<UserToastRequested> toasts;

    /**
     * @param event the event of a change; its toast appears after the commit.
     */
    @EventListener
    public void on(final UserProfileEvent event) {
        if (CurrentProfile.is(event.actorProfileId())) {
            ActionToasts.publish(toasts, () -> code(event).map(PREFIX::concat));
        }
    }

    private static Optional<String> code(final UserProfileEvent event) {
        String code = switch (event) {
            case UserProfileChanged changed -> CHANGES.get(changed.change());
            case UserProfileRolesChanged roles -> ROLES.get(roles.cause());
            case UserProfileClosed ignored -> CLOSED;
            default -> null;
        };
        return Optional.ofNullable(code);
    }

    @Override
    public Optional<String> text(final String code, final List<String> arguments, final Locale locale) {
        // A missing entry concerns every data object with a history, so its code has no prefix (ADR-053).
        boolean missingEntry = HistoryWriter.TOAST.equals(code);
        if (!missingEntry && !code.startsWith(PREFIX)) {
            return Optional.empty();
        }
        String key = "user-profile.message." + (missingEntry ? code : code.substring(PREFIX.length()));
        UserProfileTexts texts = UserProfileTexts.forLocale(locale);
        return texts.has(key) ? Optional.of(texts.text(key)) : Optional.empty();
    }
}
