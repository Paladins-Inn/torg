/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.persistence.history.web.HistoryRow;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Links the UUIDs of the owners in the {@code private} history entry of an assignment ({@code Changed owner: from <id>
 * to <id>}, ADR-041, ADR-053) to the search of the profile list. The text decides, because the history stores only
 * texts; a text of a user that looks the same gets the same harmless link.
 */
final class OwnerChangeText {
    private static final String UUID_PATTERN = "[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}";
    private static final Pattern ID = Pattern.compile(UUID_PATTERN);
    private static final Pattern ENTRY = Pattern.compile(
            "Changed owner: from (?:" + UUID_PATTERN + "|none) to " + UUID_PATTERN);

    private OwnerChangeText() {
    }

    /**
     * @param entry  the history entry.
     * @param search the URL of the search of the profile list, to which the UUID is appended; {@code null} if the
     *               reader does not search profiles by their UUID.
     * @return the text in parts with the links of the UUIDs; one part without link for every other entry.
     */
    static List<HistoryRow.Part> partsOf(final HistoryEntry entry, final String search) {
        String text = entry.getData();
        if (search == null || entry.getType() != HistoryType.PRIVATE || !ENTRY.matcher(text).matches()) {
            return List.of(new HistoryRow.Part(text, null));
        }
        List<HistoryRow.Part> parts = new ArrayList<>();
        Matcher ids = ID.matcher(text);
        int end = 0;
        while (ids.find()) {
            parts.add(new HistoryRow.Part(text.substring(end, ids.start()), null));
            parts.add(new HistoryRow.Part(ids.group(), search + ids.group()));
            end = ids.end();
        }
        return List.copyOf(parts);
    }
}
