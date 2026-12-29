/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.core.persistence.history.web.HistoryRow.Part;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The links of the owners in the private history entry of an assignment (ADR-041, ADR-064). */
class OwnerChangeTextTest {
    private static final String FORMER = "0a000000-0000-4000-8000-0000000000a1";
    private static final String OWNER = "0a000000-0000-4000-8000-0000000000a2";
    private static final String SEARCH = "/ctx/user-profile?text=";

    private static HistoryEntry entry(final HistoryType type, final String text) {
        return HistoryEntry.builder().type(type).data(text).build();
    }

    @Test
    void bothOwnersLeadToTheSearch() {
        assertThat(OwnerChangeText.partsOf(entry(HistoryType.PRIVATE,
                "Changed owner: from " + FORMER + " to " + OWNER), SEARCH)).containsExactly(
                new Part("Changed owner: from ", null), new Part(FORMER, SEARCH + FORMER), new Part(" to ", null),
                new Part(OWNER, SEARCH + OWNER));
        assertThat(OwnerChangeText.partsOf(entry(HistoryType.PRIVATE, "Changed owner: from none to " + OWNER),
                SEARCH)).containsExactly(new Part("Changed owner: from none to ", null),
                new Part(OWNER, SEARCH + OWNER));
    }

    @Test
    void everythingElseIsPlainText() {
        String text = "Changed owner: from none to " + OWNER;
        assertThat(OwnerChangeText.partsOf(entry(HistoryType.PRIVATE, text), null))
                .containsExactly(new Part(text, null));
        assertThat(OwnerChangeText.partsOf(entry(HistoryType.PUBLIC, text), SEARCH))
                .containsExactly(new Part(text, null));
        assertThat(OwnerChangeText.partsOf(entry(HistoryType.PRIVATE, "Note about " + OWNER), SEARCH))
                .containsExactly(new Part("Note about " + OWNER, null));
    }
}
