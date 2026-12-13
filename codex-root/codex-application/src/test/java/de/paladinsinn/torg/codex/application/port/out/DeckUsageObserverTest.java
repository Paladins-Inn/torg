/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.application.port.in.DeckArchiveFormat;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;

/** Verifies the no-op deck usage observer. */
class DeckUsageObserverTest {

    @Test
    void noOpAcceptsEveryDownloadSilently() {
        assertThatCode(() -> DeckUsageObserver.NO_OP.downloadServed("drama", DeckArchiveFormat.FOUNDRY_SDF))
                .doesNotThrowAnyException();
        assertThatCode(() -> DeckUsageObserver.NO_OP.downloadServed(null, null)).doesNotThrowAnyException();
    }
}
