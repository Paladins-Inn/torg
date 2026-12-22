/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import de.paladinsinn.torg.core.notifications.api.NotificationLink;
import de.paladinsinn.torg.core.notifications.api.TemplateModel;

/** Synthetic models of the test templates. */
public final class TestModels {
    private TestModels() {
    }

    /** The model of {@code test/welcome.jte}. */
    public record Welcome(String name, String faction, int points, NotificationLink link) implements TemplateModel {
    }

    /** The model of {@code test/hostile.jte}: one hostile value in every expression type. */
    @SuppressWarnings("java:S107")
    public record Hostile(String text, Level level, int count, long big, double ratio, short small, boolean flag,
                          char letter, byte tiny, float single, Integer boxed) implements TemplateModel {
    }

    /** An enum whose names contain Markdown syntax. */
    public enum Level {
        TOP_SECRET
    }
}
