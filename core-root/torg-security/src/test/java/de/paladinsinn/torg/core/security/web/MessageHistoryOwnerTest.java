/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/** The opaque owner of the notification history (ADR-024): stable for a profile, random for a session without one. */
class MessageHistoryOwnerTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000e1");

    @Test
    void aProfileHasOneOwnerPerApplicationThatDoesNotRevealTheProfile() {
        String owner = MessageHistoryOwner.ofProfile("torg.syn", PROFILE);

        assertThat(owner).hasSize(64).doesNotContain(PROFILE.toString())
                .isEqualTo(MessageHistoryOwner.ofProfile("torg.syn", PROFILE))
                .isNotEqualTo(MessageHistoryOwner.ofProfile("torg.other", PROFILE))
                .isNotEqualTo(MessageHistoryOwner.ofProfile("torg.syn", UUID.randomUUID()));
        assertThat(MessageHistoryOwner.ofProfile("torg.syn", null)).isNull();
    }

    @Test
    void aSessionKeepsItsRandomOwnerUntilANewSignIn() {
        MockHttpSession session = new MockHttpSession();
        String owner = MessageHistoryOwner.ofSession(session);

        assertThat(owner).isNotBlank().isNotEqualTo(session.getId())
                .isEqualTo(MessageHistoryOwner.ofSession(session))
                .isNotEqualTo(MessageHistoryOwner.ofSession(new MockHttpSession()));

        MessageHistoryOwner.renew(session);
        assertThat(MessageHistoryOwner.ofSession(session)).isNotEqualTo(owner);
        assertThat(MessageHistoryOwner.ofSession(null)).isNull();
    }

    @Test
    void aMissingDigestAlgorithmFails() {
        assertThatIllegalStateException().isThrownBy(() -> MessageHistoryOwner.digest("x", "no-such-digest"));
    }
}
