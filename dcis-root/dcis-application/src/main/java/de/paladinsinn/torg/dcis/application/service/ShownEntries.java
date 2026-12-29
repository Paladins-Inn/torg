/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The change of a set that a form submits as a whole. Only what the user changed counts: an entry that somebody else
 * removed after the form was opened does not come back, and an entry that somebody else added stays.
 *
 * @author klenkes74
 * @since 4.2.0
 */
final class ShownEntries {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private ShownEntries() {
    }

    /**
     * @param stored    the stored entries.
     * @param shown     the entries that the form showed; {@code null} if the submitted entries replace the stored ones.
     * @param submitted the submitted entries.
     * @param <T>       the type of the entries.
     * @return the stored entries without the ones that the user removed and with the ones that the user added.
     */
    static <T> Set<T> merge(final Set<T> stored, final Set<T> shown, final Set<T> submitted) {
        if (shown == null) {
            return submitted;
        }
        Set<T> result = new LinkedHashSet<>(stored);
        result.removeIf(entry -> shown.contains(entry) && !submitted.contains(entry));
        submitted.stream().filter(entry -> !shown.contains(entry)).forEach(result::add);
        return result;
    }
}
