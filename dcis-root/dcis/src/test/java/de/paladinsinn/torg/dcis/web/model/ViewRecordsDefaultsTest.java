/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The records of the views copy their lists and replace missing ones with empty ones; the faction detail has a
 * constructor without the XP balance.
 */
class ViewRecordsDefaultsTest {
    @Test
    void aMissingListOfAPartyIsEmpty() {
        assertThat(new ArbitrationPartyView("p", "SYN", "role", null).roles()).isEmpty();
        assertThat(new ArbitrationPartyView("p", "SYN", "role", List.of(new Option("a", "A", true))).roles())
                .hasSize(1);
    }

    @Test
    void missingListsOfTheArbitrationFormAreEmpty() {
        ArbitrationFormView missing = new ArbitrationFormView(null, false, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null);
        ArbitrationFormView given = new ArbitrationFormView(null, false, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, List.of(), List.of(new Option("a", "A", true)),
                List.of(new Option("b", "B", false)), List.of("error"), java.util.Set.of("name"));

        assertThat(missing.parties()).isEmpty();
        assertThat(missing.candidates()).isEmpty();
        assertThat(missing.roles()).isEmpty();
        assertThat(missing.errors()).isEmpty();
        assertThat(missing.invalid()).isEmpty();
        assertThat(given.candidates()).hasSize(1);
        assertThat(given.roles()).hasSize(1);
        assertThat(given.errors()).containsExactly("error");
        assertThat(given.invalid()).containsExactly("name");
    }

    @Test
    void theFactionDetailWithoutBalanceHasNoXp() {
        FactionDetailView view = new FactionDetailView(null, "id", "slug", "SYN", null, null, null, null, "c", "m",
                true, "e", "d", "h");

        assertThat(view.xp()).isNull();
        assertThat(view.slug()).isEqualTo("slug");
    }
}
