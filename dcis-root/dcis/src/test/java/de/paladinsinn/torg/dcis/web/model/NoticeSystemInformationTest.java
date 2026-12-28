/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NoticeSystemInformationTest {
    @Test
    void aConflictLeadsToThePageAsAToastAndTheResultsAreNoNotifications() {
        assertThat(Notice.of("system-information-conflict")).contains(Notice.SYSTEM_INFORMATION_CONFLICT);
        assertThat(Notice.SYSTEM_INFORMATION_CONFLICT.at(Frame.SYSTEM_INFORMATION))
                .isEqualTo("/admin/system-information?notice=system-information-conflict");
        assertThat(Notice.SYSTEM_INFORMATION_CONFLICT.at("/x?tab=a"))
                .isEqualTo("/x?tab=a&notice=system-information-conflict");
        assertThat(Notice.SYSTEM_INFORMATION_CONFLICT.severity().autoHide()).isFalse();
        // The result of an action comes from its event (ADR-024), so no address can show one.
        assertThat(Notice.of("system-information-saved")).isEmpty();
        assertThat(Notice.of("system-information-deleted")).isEmpty();
    }
}
