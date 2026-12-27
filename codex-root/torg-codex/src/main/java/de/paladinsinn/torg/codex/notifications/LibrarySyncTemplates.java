/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.notifications;

import de.paladinsinn.torg.core.notifications.api.NotificationLink;
import de.paladinsinn.torg.core.notifications.api.TemplateModel;

/**
 * The message templates of the library sync of the Torg Codex (ADR-055) in {@code src/main/jte-notifications}. The
 * Torg Codex UI is English (ADR-044), so are the messages.
 *
 * @author klenkes74
 * @since 3.2.0
 */
public final class LibrarySyncTemplates {
    /** The template for a user profile whose background library sync failed. */
    public static final String FAILED = "library-sync-failed";

    private LibrarySyncTemplates() {
    }

    /**
     * @param reauthRequired whether the DriveThruRPG session ended and the user has to sign in again.
     * @param link           the link to the sign-in of the Torg Codex; {@code null} without a base URL.
     */
    public record Failed(boolean reauthRequired, NotificationLink link) implements TemplateModel {
    }
}
