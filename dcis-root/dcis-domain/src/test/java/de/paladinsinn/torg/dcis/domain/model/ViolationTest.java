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
    void argumentsAreCopiedAndNullBecomesEmpty() {
        List<Object> args = new ArrayList<>(List.of(1));
        Violation violation = new Violation("f", "c", args);
        args.add(2);

        assertThat(violation.args()).containsExactly(1);
        assertThat(new Violation("f", "c", null).args()).isEmpty();
    }
}
