/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The visibility of the history entries (ADR-053) and the visibility of the events of each type. */
class HistoryVisibilityTest {
    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    @Test
    void theSlugsAreLowerCaseAndParseIgnoringTheCase() {
        assertThat(HistoryVisibility.PUBLIC.slug()).isEqualTo("public");
        assertThat(HistoryVisibility.ofSlug(" Secret ")).contains(HistoryVisibility.SECRET);
        assertThat(HistoryVisibility.ofSlug("private")).contains(HistoryVisibility.PRIVATE);
        assertThat(HistoryVisibility.ofSlug("hidden")).isEmpty();
        assertThat(HistoryVisibility.ofSlug(null)).isEmpty();
    }

    @Test
    void theProfileAndItsRolesArePublicTheCredentialsAndTheLifecyclePrivate() {
        assertThat(ProfileHistoryType.ROLES_CHANGED.defaultVisibility()).isEqualTo(HistoryVisibility.PUBLIC);
        assertThat(ProfileHistoryType.ROLE_RESIGNED.defaultVisibility()).isEqualTo(HistoryVisibility.PUBLIC);
        assertThat(ProfileHistoryType.API_KEY_CREATED.defaultVisibility()).isEqualTo(HistoryVisibility.PRIVATE);
        assertThat(ProfileHistoryType.DISCORD_LINKED.defaultVisibility()).isEqualTo(HistoryVisibility.PRIVATE);
        assertThat(ProfileHistoryType.LOCKED.defaultVisibility()).isEqualTo(HistoryVisibility.PRIVATE);
        assertThat(ProfileHistoryType.NOTE.defaultVisibility()).isEqualTo(HistoryVisibility.PRIVATE);
    }

    @Test
    void anEventTakesTheVisibilityOfItsTypeUnlessItNamesOne() {
        UUID profile = UUID.randomUUID();
        UUID creator = UUID.randomUUID();
        ProfileHistoryEvent typed = ProfileHistoryEvent.of(UUID.randomUUID(), profile, creator,
                ProfileHistoryType.ROLES_CHANGED, "granted: admin", Clock.fixed(NOW, ZoneOffset.UTC));
        assertThat(typed.visibility()).isEqualTo(HistoryVisibility.PUBLIC);
        assertThat(new ProfileHistoryEvent(UUID.randomUUID(), profile, null, ProfileHistoryType.LOCKED, null, NOW)
                .visibility()).isEqualTo(HistoryVisibility.PRIVATE);
        ProfileHistoryEvent note = new ProfileHistoryEvent(UUID.randomUUID(), profile, creator,
                ProfileHistoryType.NOTE, "text", NOW, HistoryVisibility.SECRET);
        assertThat(note.visibility()).isEqualTo(HistoryVisibility.SECRET);
        ProfileHistoryEvent anonymous = note.withoutCreator();
        assertThat(anonymous.creatorProfileId()).isNull();
        assertThat(anonymous).usingRecursiveComparison().ignoringFields("creatorProfileId").isEqualTo(note);
    }
}
