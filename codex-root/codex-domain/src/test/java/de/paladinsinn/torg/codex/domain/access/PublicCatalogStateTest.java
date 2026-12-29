/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Faction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** What may leave the Torg Codex of a faction and a cosm: only the state that an anonymous reader sees (ADR-019). */
class PublicCatalogStateTest {
    private static final CatalogAccessPolicy POLICY = new CatalogAccessPolicy();
    private static final UUID ID = new UUID(1, 1);
    private static final UUID LOGO = new UUID(1, 2);
    private static final UUID FAVICON = new UUID(1, 3);
    private static final UUID ICON = new UUID(1, 4);

    private static Faction faction(final String system, final String text, final String... products) {
        return new Faction(ID, "syn-faction", "SYN Faction", null, Set.of(products), "syn-cosm", system, text, LOGO,
                FAVICON, ICON);
    }

    @Test
    void aFreeFactionKeepsItsValues() {
        var state = PublicFaction.of(faction("SYN Archive", "SYN <IF:core-rulebook>free</IF> text.", "syn-b",
                "core-rulebook"), POLICY);

        assertThat(state).contains(new PublicFaction(ID, "syn-faction", "SYN Faction", false, "syn-cosm", "SYN Archive",
                "SYN free text.", java.util.List.of("core-rulebook", "syn-b"), LOGO, FAVICON, ICON));
    }

    @Test
    void aBoundFactionKeepsOnlyItsIdentifiersAndImages() {
        var state = PublicFaction.of(faction("SYN BOUND archive", "SYN BOUND text.", "sourcebook-aysle"), POLICY);

        assertThat(state).contains(new PublicFaction(ID, "syn-faction", "SYN Faction", true, null, null, null,
                java.util.List.of("sourcebook-aysle"), LOGO, FAVICON, ICON));
        assertThat(state.orElseThrow().toString()).doesNotContain("BOUND").doesNotContain("syn-cosm");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {" ", "Free. <IF:sourcebook-aysle>BOUND</IF>", "<IF:!sourcebook-aysle>Hint</IF>",
            "<IF:sourcebook-aysle>BOUND", "BOUND</IF>"})
    void aCensoredOrMalformedTextIsLeftOut(final String text) {
        var state = PublicFaction.of(faction(text, text, "core-rulebook"), POLICY).orElseThrow();

        assertThat(state.description()).isNull();
        assertThat(state.systemName()).isNull();
        assertThat(state.restricted()).isFalse();
    }

    @Test
    void anUnassignedEntryHasNoPublicState() {
        assertThat(PublicFaction.of(faction(null, "BOUND"), POLICY)).isEmpty();
        assertThat(PublicCosm.of(cosm(), POLICY)).isEmpty();
    }

    @Test
    void aCosmHasOnlyItsIdentifiersAndName() {
        assertThat(PublicCosm.of(cosm("sourcebook-aysle"), POLICY)).contains(new PublicCosm(ID, "syn-cosm", "SYN Cosm"));
        assertThat(PublicCosm.of(cosm("core-rulebook"), POLICY)).contains(new PublicCosm(ID, "syn-cosm", "SYN Cosm"));
    }

    private static Cosm cosm(final String... products) {
        return new Cosm(ID, "syn-cosm", "SYN Cosm", null, Set.of(products), Map.of("Magic", 1), "BOUND", "BOUND laws");
    }
}
