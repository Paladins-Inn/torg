/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class HistoryEntryAddedTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final HistoryOwnerType TYPE = HistoryOwnerType.values()[0];

    @Test
    void theEventNamesTheObjectAndTheUser() {
        assertThat(new HistoryEntryAdded(TYPE, ID, ID).actor()).isEqualTo(ID);
        assertThatNullPointerException().isThrownBy(() -> new HistoryEntryAdded(null, ID, ID));
        assertThatNullPointerException().isThrownBy(() -> new HistoryEntryAdded(TYPE, null, ID));
        assertThatNullPointerException().isThrownBy(() -> new HistoryEntryAdded(TYPE, ID, null));
    }
}
