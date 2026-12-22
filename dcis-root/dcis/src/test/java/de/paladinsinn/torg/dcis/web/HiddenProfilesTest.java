/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A user profile the viewer may not see answers like an unknown one (404), so the pages never reveal it.
 */
class HiddenProfilesTest {
    private static final UUID ID = UUID.fromString("90000000-0000-4000-8000-0000000000d1");

    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final OperativeCaller caller = new OperativeCaller("syn-other", Set.of("HANDLER"));

    @Test
    void aVisibleProfileIsReturned() {
        UserProfile profile = UserProfile.builder().id(ID).build();
        when(query.get(ID, caller)).thenReturn(profile);

        assertThat(HiddenProfiles.visible(query, ID, caller)).isSameAs(profile);
        assertThat(HiddenProfiles.visible(ID, caller, () -> "briefings")).isEqualTo("briefings");
    }

    @Test
    void aDeniedReadAnswersAsAnUnknownProfile() {
        when(query.get(ID, caller)).thenThrow(new OperativeAccessDeniedException("syn-other", ID));

        assertThatThrownBy(() -> HiddenProfiles.visible(query, ID, caller))
                .isInstanceOf(UserProfileNotFoundException.class);
        assertThatThrownBy(() -> HiddenProfiles.visible(ID, caller, () -> {
            throw new OperativeAccessDeniedException("syn-other", null);
        })).isInstanceOf(UserProfileNotFoundException.class);
    }

    @Test
    void anUnknownProfileStaysUnknown() {
        when(query.get(ID, caller)).thenThrow(new UserProfileNotFoundException(ID));

        assertThatThrownBy(() -> HiddenProfiles.visible(query, ID, caller))
                .isInstanceOf(UserProfileNotFoundException.class);
    }
}
