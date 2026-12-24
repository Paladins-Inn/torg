/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FormResultTest {
    private static final TimeInputError REQUIRED = new TimeInputError(TimeInputPart.DATE, TimeInputError.DATE_REQUIRED);

    @Test
    void aValidResultHasAValueAndNoErrors() {
        var result = FormResult.valid("x");

        assertThat(result.isValid()).isTrue();
        assertThat(result.value()).contains("x");
        assertThat(result.errors()).isEmpty();
        assertThat(FormResult.valid(null).value()).isEmpty();
    }

    @Test
    void anInvalidResultHasErrorsAndNoValue() {
        var errors = new ArrayList<>(List.of(REQUIRED));
        var result = FormResult.<String>invalid(errors);
        errors.clear();

        assertThat(result.isValid()).isFalse();
        assertThat(result.value()).isEmpty();
        assertThat(result.errors()).containsExactly(REQUIRED);
    }

    @Test
    void anInvalidResultNeedsAnError() {
        assertThatThrownBy(() -> FormResult.invalid(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> FormResult.invalid(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anErrorTellsWhetherOnlyAValueIsMissing() {
        assertThat(REQUIRED.missing()).isTrue();
        assertThat(new TimeInputError(TimeInputPart.MINUTE, TimeInputError.MINUTE_RASTER).missing()).isFalse();
    }
}
