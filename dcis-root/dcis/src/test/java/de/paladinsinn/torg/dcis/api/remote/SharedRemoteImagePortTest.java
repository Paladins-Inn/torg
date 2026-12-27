/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.remote;

import de.paladinsinn.torg.core.application.image.RemoteImageImportException;
import de.paladinsinn.torg.dcis.application.port.out.RemoteImageException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The image import of the faction images over the shared import of torg-content (ADR-042): the bytes pass through, a
 * refusal keeps its reason, and without the shared import every URL is refused. The checks of the shared import are
 * tested in torg-content.
 */
class SharedRemoteImagePortTest {
    private static final String URL = "https://images.example.org/logo.png";

    @Test
    void theBytesOfTheSharedImportPassThrough() {
        SharedRemoteImagePort port = new SharedRemoteImagePort(url -> new byte[]{1, 2});

        assertThat(port.enabled()).isTrue();
        assertThat(port.fetch(URL)).containsExactly(1, 2);
    }

    @Test
    void aRefusalKeepsItsReason() {
        for (RemoteImageImportException.Reason reason : RemoteImageImportException.Reason.values()) {
            SharedRemoteImagePort port = new SharedRemoteImagePort(url -> {
                throw new RemoteImageImportException(reason, "SYN refused");
            });

            assertThatThrownBy(() -> port.fetch(URL)).isInstanceOfSatisfying(RemoteImageException.class, e -> {
                assertThat(e.getReason().name()).isEqualTo(reason.name());
                assertThat(e).hasMessage("SYN refused").hasCauseInstanceOf(RemoteImageImportException.class);
            });
        }
    }

    @Test
    void withoutTheSharedImportEveryUrlIsRefused() {
        SharedRemoteImagePort port = new SharedRemoteImagePort(null);

        assertThat(port.enabled()).isFalse();
        assertThatThrownBy(() -> port.fetch(URL)).isInstanceOfSatisfying(RemoteImageException.class,
                e -> assertThat(e.getReason()).isEqualTo(RemoteImageException.Reason.FORBIDDEN));
    }
}
