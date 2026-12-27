/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RemoteImageImportExceptionTest {
    @Test
    void theExceptionKeepsItsReasonMessageAndCause() {
        var cause = new IllegalStateException("SYN cause");

        var plain = new RemoteImageImportException(RemoteImageImportException.Reason.FORBIDDEN, "SYN forbidden");
        var caused = new RemoteImageImportException(RemoteImageImportException.Reason.TOO_LARGE, "SYN large", cause);

        assertThat(plain.getReason()).isEqualTo(RemoteImageImportException.Reason.FORBIDDEN);
        assertThat(plain).hasMessage("SYN forbidden").hasNoCause();
        assertThat(caused.getReason()).isEqualTo(RemoteImageImportException.Reason.TOO_LARGE);
        assertThat(caused).hasMessage("SYN large").hasCause(cause);
        RemoteImageImport port = url -> new byte[]{1};
        assertThat(port.fetch("https://images.example.org/a.png")).containsExactly(1);
    }
}
