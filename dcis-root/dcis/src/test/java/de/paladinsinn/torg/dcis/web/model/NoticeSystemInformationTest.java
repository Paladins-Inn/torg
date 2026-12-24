/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NoticeSystemInformationTest {
    @Test
    void theNotificationsOfTheSystemInformationLeadToTheirPageAsToasts() {
        assertThat(Notice.of("system-information-saved")).contains(Notice.SYSTEM_INFORMATION_SAVED);
        assertThat(Notice.of("system-information-deleted")).contains(Notice.SYSTEM_INFORMATION_DELETED);
        assertThat(Notice.of("system-information-conflict")).contains(Notice.SYSTEM_INFORMATION_CONFLICT);
        assertThat(Notice.SYSTEM_INFORMATION_SAVED.at(Frame.SYSTEM_INFORMATION))
                .isEqualTo("/admin/system-information?notice=system-information-saved");
        assertThat(Notice.SYSTEM_INFORMATION_SAVED.path()).isEqualTo("/?notice=system-information-saved");
        assertThat(Notice.SYSTEM_INFORMATION_CONFLICT.severity().autoHide()).isFalse();
        assertThat(Notice.SYSTEM_INFORMATION_SAVED.severity().autoHide()).isTrue();
        assertThat(Notice.SYSTEM_INFORMATION_DELETED.inPlace()).isFalse();
    }
}
