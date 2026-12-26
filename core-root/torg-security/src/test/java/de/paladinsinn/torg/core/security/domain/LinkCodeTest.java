/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/** The one-time link codes and the history events (ADR-064). All data is synthetic. */
class LinkCodeTest {
    private static final Instant EXPIRES = Instant.parse("2026-12-24T10:10:00Z");
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-000000000001");

    @Test
    void aCodeHasEightUnambiguousCharactersAndNeverShows() {
        LinkCodeSecret code = LinkCodeSecret.generate(new SecureRandom());
        assertThat(code.value()).matches("[A-HJ-NP-Z2-9]{8}");
        assertThat(code.toString()).doesNotContain(code.value());
        assertThat(LinkCodeSecret.parse(" " + code.value().toLowerCase(java.util.Locale.ROOT) + " ")).contains(code);
        assertThat(LinkCodeSecret.parse(null)).isEmpty();
        assertThat(LinkCodeSecret.parse("O0I1O0I1")).isEmpty();
        assertThatIllegalArgumentException().isThrownBy(() -> new LinkCodeSecret("short"));
        assertThatIllegalArgumentException().isThrownBy(() -> new LinkCodeSecret(null));
    }

    @Test
    void aStoredCodeExpiresAndHidesItsDigest() {
        LinkCode code = new LinkCode("digest-value", PROFILE, LinkCode.DISCORD, EXPIRES);
        assertThat(code.isExpired(EXPIRES.minusSeconds(1))).isFalse();
        assertThat(code.isExpired(EXPIRES)).isTrue();
        assertThat(code.toString()).doesNotContain("digest-value");
        assertThatNullPointerException().isThrownBy(() -> new LinkCode(null, PROFILE, "p", EXPIRES));
        assertThatNullPointerException().isThrownBy(() -> new LinkCode("d", null, "p", EXPIRES));
        assertThatNullPointerException().isThrownBy(() -> new LinkCode("d", PROFILE, null, EXPIRES));
        assertThatNullPointerException().isThrownBy(() -> new LinkCode("d", PROFILE, "p", null));
    }

    @Test
    void historyEventsCutLongDataAndNeedTheirFields() {
        ProfileHistoryEvent event = new ProfileHistoryEvent(UUID.randomUUID(), PROFILE, null,
                ProfileHistoryType.CREATED, "x".repeat(5001), EXPIRES);
        assertThat(event.data()).hasSize(5000);
        assertThat(new ProfileHistoryEvent(UUID.randomUUID(), PROFILE, null, ProfileHistoryType.LOCKED, null,
                EXPIRES).data()).isNull();
        assertThat(ProfileHistoryEvent.of(UUID.randomUUID(), PROFILE, PROFILE, ProfileHistoryType.MODIFIED, "d",
                java.time.Clock.fixed(EXPIRES, java.time.ZoneOffset.UTC)).created()).isEqualTo(EXPIRES);
        assertThatNullPointerException().isThrownBy(() -> new ProfileHistoryEvent(null, PROFILE, null,
                ProfileHistoryType.LOCKED, null, EXPIRES));
        assertThatNullPointerException().isThrownBy(() -> new ProfileHistoryEvent(UUID.randomUUID(), null, null,
                ProfileHistoryType.LOCKED, null, EXPIRES));
        assertThatNullPointerException().isThrownBy(() -> new ProfileHistoryEvent(UUID.randomUUID(), PROFILE, null,
                null, null, EXPIRES));
        assertThatNullPointerException().isThrownBy(() -> new ProfileHistoryEvent(UUID.randomUUID(), PROFILE, null,
                ProfileHistoryType.LOCKED, null, null));
        assertThat(ProfileHistoryType.valueOf("API_KEY_REVOKED").name()).hasSizeLessThanOrEqualTo(32);
    }
}
