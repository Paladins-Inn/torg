/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.message;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class UserToastRequestedTest {
    @Test
    void theEventCarriesTheCodeAndTheArgumentsAsText() {
        assertThat(UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "briefing-saved")).isEqualTo(
                new UserToastRequested(UserToastRequested.Severity.SUCCESS, "briefing-saved", List.of()));
        assertThat(UserToastRequested.of(UserToastRequested.Severity.WARNING, "limit.reached", 3, "x").arguments())
                .containsExactly("3", "x");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "The briefing is saved.", "<b>x</b>", "Saved", "a--b", "-a", "a-"})
    void aTextIsNoCode(final String code) {
        assertThatIllegalArgumentException().isThrownBy(() -> UserToastRequested.of(UserToastRequested.Severity.SUCCESS, code));
    }

    @Test
    void aVeryLongCodeIsCheckedWithoutADeepStack() {
        String code = "a" + ".b-1".repeat(100_000);

        assertThat(UserToastRequested.of(UserToastRequested.Severity.INFO, code).code()).isEqualTo(code);
        assertThatIllegalArgumentException().isThrownBy(() -> UserToastRequested.of(UserToastRequested.Severity.INFO,
                code + "."));
    }

    @Test
    void severityAndCodeAreRequired() {
        assertThatNullPointerException().isThrownBy(() -> UserToastRequested.of(null, "a"));
        assertThatNullPointerException().isThrownBy(() -> UserToastRequested.of(UserToastRequested.Severity.SUCCESS, null));
    }
}
