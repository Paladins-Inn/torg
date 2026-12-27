/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain.event;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/** The events of the lifecycle of a user profile (ADR-064): the creation, the change of the name, and the deletion. */
class UserProfileLifecycleEventsTest {
    private static final Instant NOW = Instant.parse("2026-12-27T10:00:00Z");
    private static final UUID PROFILE = UUID.fromString("0c000000-0000-4000-8000-000000000011");
    private static final UUID ACTOR = UUID.fromString("0c000000-0000-4000-8000-000000000012");

    @Test
    void theCreationNamesTheNewProfileAsItsActorAndMayHaveNoName() {
        UserProfileEvent created = new UserProfileCreated(PROFILE, "Syn Name", NOW);
        assertThat(created.profileId()).isEqualTo(PROFILE);
        assertThat(created.actorProfileId()).isEqualTo(PROFILE);
        assertThat(created.occurredAt()).isEqualTo(NOW);
        assertThat(((UserProfileCreated) created).name()).isEqualTo("Syn Name");
        assertThat(new UserProfileCreated(PROFILE, null, NOW).name()).isNull();
        assertThatNullPointerException().isThrownBy(() -> new UserProfileCreated(null, "Syn Name", NOW));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileCreated(PROFILE, "Syn Name", null));
    }

    @Test
    void theRenameCarriesTheNewNameAndTheActor() {
        UserProfileRenamed renamed = new UserProfileRenamed(PROFILE, "Syn Renamed", ACTOR, NOW);
        assertThat(renamed.name()).isEqualTo("Syn Renamed");
        assertThat(renamed.actorProfileId()).isEqualTo(ACTOR);
        assertThat(new UserProfileRenamed(PROFILE, null, null, NOW).actorProfileId()).isNull();
        assertThatNullPointerException().isThrownBy(() -> new UserProfileRenamed(null, "Syn", ACTOR, NOW));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileRenamed(PROFILE, "Syn", ACTOR, null));
    }

    @Test
    void theDeletionCarriesTheIdOnlyAndHasNoActor() {
        UserProfileDeleted deleted = new UserProfileDeleted(PROFILE, NOW);
        assertThat(deleted.profileId()).isEqualTo(PROFILE);
        assertThat(deleted.actorProfileId()).isNull();
        assertThat(deleted.occurredAt()).isEqualTo(NOW);
        assertThatNullPointerException().isThrownBy(() -> new UserProfileDeleted(null, NOW));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileDeleted(PROFILE, null));
    }
}
