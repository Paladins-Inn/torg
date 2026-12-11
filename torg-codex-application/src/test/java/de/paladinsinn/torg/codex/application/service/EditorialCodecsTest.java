/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.service.EditorialCodecs.Codec;
import de.paladinsinn.torg.codex.application.service.EditorialCodecs.PriceValue;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static de.paladinsinn.torg.codex.application.service.EditorialCodecs.INVALID;
import static org.assertj.core.api.Assertions.assertThat;

class EditorialCodecsTest {

    private final Codec codec = EditorialCodecs.price();

    @Test
    void rendersNullAsNull() {
        assertThat(codec.render(null)).isNull();
    }

    @Test
    void rendersBothPartsAsAMap() {
        assertThat(codec.render(new PriceValue(300L, 12))).isEqualTo(Map.of("money", 300L, "influence", 12));
    }

    @Test
    void parsesSubmittedStringsIntoAPriceValue() {
        List<Issue> issues = new ArrayList<>();
        Object parsed = codec.parse("price", Map.of("money", "300", "influence", "12"), issues);

        assertThat(issues).isEmpty();
        assertThat(parsed).isEqualTo(new PriceValue(300L, 12));
    }

    @Test
    void parsesNativeNumbersFromTheJsonApi() {
        List<Issue> issues = new ArrayList<>();
        Object parsed = codec.parse("price", Map.of("money", 300, "influence", 12), issues);

        assertThat(issues).isEmpty();
        assertThat(parsed).isEqualTo(new PriceValue(300L, 12));
    }

    @Test
    void bothPartsBlankParsesToNull() {
        List<Issue> issues = new ArrayList<>();
        Object parsed = codec.parse("price", Map.of("money", "", "influence", ""), issues);

        assertThat(issues).isEmpty();
        assertThat(parsed).isNull();
    }

    @Test
    void nonNumericMoneyIsInvalidAndReportsAnIssueKeyedToTheChild() {
        List<Issue> issues = new ArrayList<>();
        Object parsed = codec.parse("price", Map.of("money", "not-a-number", "influence", "12"), issues);

        assertThat(parsed).isSameAs(INVALID);
        assertThat(issues).extracting(Issue::field).containsExactly("price.money");
    }

    @Test
    void nonNumericInfluenceIsInvalidAndReportsAnIssueKeyedToTheChild() {
        List<Issue> issues = new ArrayList<>();
        Object parsed = codec.parse("price", Map.of("money", "300", "influence", "not-a-number"), issues);

        assertThat(parsed).isSameAs(INVALID);
        assertThat(issues).extracting(Issue::field).containsExactly("price.influence");
    }

    @Test
    void plainDelegatesToPriceFormat() {
        assertThat(codec.plain(new PriceValue(300L, 12))).isEqualTo("300 (12)");
        assertThat(codec.plain(null)).isEmpty();
    }
}
