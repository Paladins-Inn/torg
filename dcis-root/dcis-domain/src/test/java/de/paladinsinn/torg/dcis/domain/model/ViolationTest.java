/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ViolationTest {
    @Test
    void messagesAreEnglishTexts() {
        assertThat(Violation.of("name", Violation.REQUIRED).message()).isEqualTo("name must not be null.");
        assertThat(Violation.of("name", Violation.LENGTH, 3, 100).message())
                .isEqualTo("name: The length of the string must be between 3 and 100 characters long.");
        assertThat(Violation.of("name", Violation.PATTERN, "^a$").message())
                .isEqualTo("name: The string must match the pattern '^a$'");
        assertThat(Violation.of("cosm", Violation.SLUG).message()).contains("cosm").contains("slug");
        assertThat(Violation.of("portraitUrl", Violation.PORTRAIT_URL).message()).contains("portraitUrl");
        assertThat(Violation.of("faction", Violation.UNKNOWN_FACTION).message()).contains("faction");
        assertThat(Violation.of("cosm", Violation.UNKNOWN_COSM).message()).contains("cosm");
        assertThat(Violation.of("slug", Violation.RESERVED, "new").message())
                .isEqualTo("slug: The string must not be the reserved word 'new'.");
        assertThat(Violation.of("x", "violation.other").message()).isEqualTo("x: violation.other");
    }

    @Test
    void messagesOfTheMissionBriefingAndDebriefRulesAreEnglishTexts() {
        assertThat(Violation.of("period", Violation.PERIOD).message()).contains("period").contains("P3M");
        assertThat(Violation.of("driveThruUrl", Violation.URL).message()).contains("driveThruUrl").contains("https");
        assertThat(Violation.of("mission", Violation.UNKNOWN_MISSION).message()).contains("mission");
        assertThat(Violation.of("faction", Violation.MISSION_WITHOUT_FACTION).message()).contains("orga or admin");
        assertThat(Violation.of("faction", Violation.FACTION_NOT_IN_MISSION).message()).contains("not assigned");
        assertThat(Violation.of("operative", Violation.FACTION_MISMATCH, "syn-other", "syn-faction").message())
                .contains("syn-other").contains("syn-faction").contains("approve");
        assertThat(Violation.of("operative", Violation.REGISTRATION_BLOCKED).message()).contains("declined");
        assertThat(Violation.of("operative", Violation.RETIRED).message()).contains("retired");
        assertThat(Violation.of("team", Violation.NOT_A_PARTICIPANT).message()).contains("takes no part");
        assertThat(Violation.of("note", Violation.UNKNOWN_NOTE).message()).contains("note to operatives");
        assertThat(Violation.of("faction", Violation.FACTION_NOT_IN_NOTE).message()).contains("not assigned");
        assertThat(Violation.of("mission", Violation.MISSION_ENDED).message()).contains("mission has ended");
        assertThat(Violation.of("note", Violation.NOTE_NOT_ACTIVE).message()).contains("not active on the day");
        assertThat(Violation.of("maxOperatives", Violation.RANGE, 1, 99).message())
                .isEqualTo("maxOperatives: The value must be between 1 and 99.");
        assertThat(Violation.of("operative", Violation.BRIEFING_FULL).message()).contains("no open place");
        assertThat(Violation.of("name", Violation.NAME_TAKEN).message())
                .contains("Another operative of the same owner");
    }

    @Test
    void argumentsAreCopiedAndNullBecomesEmpty() {
        List<Object> args = new ArrayList<>(List.of(1));
        Violation violation = new Violation("f", "c", args);
        args.add(2);

        assertThat(violation.args()).containsExactly(1);
        assertThat(new Violation("f", "c", null).args()).isEmpty();
    }
}
