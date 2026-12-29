/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.persistence.history.web.ChangeLabels;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension.FragmentViewer;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The labels of the changed fields of a user profile and readable texts for the roles, the notification channel, and the
 * data of the application (ADR-044, ADR-066).
 *
 * @param t          the texts.
 * @param scopes     the names of the scopes of the roles.
 * @param extensions the data that the application keeps for a profile.
 * @param viewer     the viewer of the history.
 */
record ProfileChangeLabels(UserProfileTexts t, RoleScopeNames scopes, List<ProfileChangeExtension> extensions,
                           FragmentViewer viewer) implements ChangeLabels {
    @Override
    public String field(final String path) {
        return extensions.stream().flatMap(extension -> extension.label(path).stream()).findFirst()
                .orElseGet(() -> t.field(path));
    }

    @Override
    public Optional<String> value(final String path, final Object value) {
        return switch (path) {
            case "roles" -> Optional.of(t.role(value.toString(), scopes));
            case "preferredNotificationChannel" -> Optional.of(t.text("user-profile.notification-channel."
                    + value.toString().toLowerCase(Locale.ROOT)));
            default -> extensions.stream().flatMap(extension -> extension.text(path, value, viewer).stream()).findFirst();
        };
    }
}
