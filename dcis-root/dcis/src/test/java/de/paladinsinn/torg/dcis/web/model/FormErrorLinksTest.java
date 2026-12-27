/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

/**
 * The links of the error summary to the fields of a form (A11Y-16): the messages that belong to a field map to its id,
 * and the period picker names the error at each of its fields.
 */
class FormErrorLinksTest {
    @Test
    void theMessagesOfAFieldMapToItsId() {
        List<String> errors = List.of("The name is required.", "The name is too long.", "The XP must be a number.", "");

        assertThat(FieldErrors.of(errors, "The name is required. The name is too long.", "f-name"))
                .containsExactly(entry("The name is required.", "f-name"), entry("The name is too long.", "f-name"));
        assertThat(FieldErrors.of(errors, null, "f-name")).isEmpty();
    }

    @Test
    void theOperativeFormAndTheOwnerPageLinkTheirField() {
        FormView form = new FormView(null, true, "/a", "/c", null, null, null, null, null, null, false, "", List.of(),
                "", null, null, "", "", "", false, "", null, List.of("Name missing.", "Other."), "Name missing.",
                null);
        AssignOwnerView owner = new AssignOwnerView(null, "id", "Name", "/a", "/c", List.of(), "", List.of(
                "Owner missing."), "Owner missing.");

        assertThat(form.errorFields()).containsExactly(entry("Name missing.", "f-name"));
        assertThat(owner.errorFields()).containsExactly(entry("Owner missing.", "f-owner"));
    }

    @Test
    void thePeriodPickerLinksEachErrorToItsField() {
        MissionFormView.PeriodPicker all = new MissionFormView.PeriodPicker("x", "y", "z", "end", "M.", "W.", "D.",
                "P.");
        MissionFormView.PeriodPicker whole = new MissionFormView.PeriodPicker("0", "0", "0", "end", null, null, null,
                "P.");
        MissionFormView.PeriodPicker valid = new MissionFormView.PeriodPicker("1", "", "", "end", null, null, null,
                null);

        assertThat(all.errorFields("Period: ")).containsExactly(entry("Period: M.", "f-period-months"),
                entry("Period: W.", "f-period-weeks"), entry("Period: D.", "f-period-days"),
                entry("Period: P.", "f-period-months"));
        assertThat(all.errorIds("months")).isEqualTo("f-period-months-error f-period-error");
        assertThat(all.errorIds("weeks")).isEqualTo("f-period-weeks-error f-period-error");
        assertThat(all.errorIds("days")).isEqualTo("f-period-days-error f-period-error");
        assertThat(whole.errorIds("weeks")).isEqualTo("f-period-error");
        assertThat(valid.errorIds("months")).isNull();
        assertThat(valid.errorFields("Period: ")).isEmpty();
        MissionFormView.PeriodPicker own = new MissionFormView.PeriodPicker("x", "", "", "end", "M.", null, null,
                null);
        assertThat(own.errorIds("months")).isEqualTo("f-period-months-error");
    }
}
