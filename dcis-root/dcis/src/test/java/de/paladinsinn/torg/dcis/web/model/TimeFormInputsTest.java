/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The time fields of the form inputs (ADR-044): the period picker counts as sent if any of its fields came, and the
 * constructors of older callers leave the new fields empty.
 */
class TimeFormInputsTest {
    private static MissionFormInput mission(final String months, final String weeks, final String days) {
        return new MissionFormInput("M", null, "2027-01-01", null, true, null, null, null, null, List.of(), null,
                null, null, null, null, months, weeks, days);
    }

    @Test
    void anyFieldOfThePeriodPickerCountsAsSent() {
        assertThat(mission("1", null, null).picksPeriod()).isTrue();
        assertThat(mission(null, "", null).picksPeriod()).isTrue();
        assertThat(mission(null, null, "3").picksPeriod()).isTrue();
        assertThat(mission(null, null, null).picksPeriod()).isFalse();
    }

    @Test
    void theConstructorsOfOlderCallersLeaveTheTimeFieldsEmpty() {
        assertThat(new MissionFormInput("M", null, "2027-01-01", "P3M", true, null, null, null, null, List.of(),
                null, null).periodMonths()).isNull();
        BriefingFormInput briefing = new BriefingFormInput("m", "f", "2027-01-01", "l", "5", "0", null, null);
        assertThat(briefing.hour()).isNull();
        assertThat(briefing.minute()).isNull();
        assertThat(briefing.timeZone()).isNull();
        assertThat(new UserProfileFormInput(1, "n", null, null, null).timeZone()).isNull();
    }
}
