/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The errors of a refused form at their fields (concept accessability.adoc, A11Y-16). */
class FormErrorsTest {
    private final List<String> summary = new ArrayList<>();
    private final FormErrors errors = new FormErrors(summary, Map.of("name", "f-name", "date", "f-date"));

    @Test
    void anErrorGoesToTheSummaryAndToItsField() {
        errors.add("name", "Name is required.");
        errors.add("name", "Name is too short.");

        assertThat(summary).containsExactly("Name is required.", "Name is too short.");
        assertThat(errors.links()).containsOnly(Map.entry("Name is required.", "f-name"),
                Map.entry("Name is too short.", "f-name"));
        assertThat(errors.errorText("f-name")).isEqualTo("Name is required. Name is too short.");
        assertThat(errors.invalid("f-name")).isEqualTo("true");
        assertThat(errors.css("f-name")).isEqualTo(" is-invalid");
        assertThat(errors.describedBy("f-name", null)).isEqualTo("f-name-error");
        assertThat(errors.describedBy("f-name", "f-name-hint")).isEqualTo("f-name-hint f-name-error");
    }

    @Test
    void anErrorWithoutAnInputStaysPlainTextInTheSummary() {
        errors.add("mission", "The mission has no faction.");
        errors.add(null, "Something else is wrong.");

        assertThat(summary).hasSize(2);
        assertThat(errors.links()).isEmpty();
    }

    @Test
    void aValidFieldHasNoMark() {
        assertThat(errors.errorText("f-date")).isNull();
        assertThat(errors.invalid("f-date")).isNull();
        assertThat(errors.css("f-date")).isEmpty();
        assertThat(errors.describedBy("f-date", null)).isNull();
        assertThat(errors.describedBy("f-date", "f-date-hint")).isEqualTo("f-date-hint");
        assertThat(FormErrors.none().links()).isEmpty();
    }

    @Test
    void onlyAMessageOfTheSummaryIsTiedToAnInput() {
        summary.add("The image is not valid.");

        errors.link("The image is not valid.", "f-image-file");
        errors.link("The image is not valid.", null);
        errors.link("Another message.", "f-name");

        assertThat(errors.links()).containsOnly(Map.entry("The image is not valid.", "f-image-file"));
    }

    @Test
    void theLinksOfTheViewComeFirst() {
        errors.add("name", "Same text.");
        errors.add("date", "Date is required.");

        assertThat(errors.links(Map.of("Same text.", "f-other"))).containsOnly(Map.entry("Same text.", "f-other"),
                Map.entry("Date is required.", "f-date"));
    }
}
