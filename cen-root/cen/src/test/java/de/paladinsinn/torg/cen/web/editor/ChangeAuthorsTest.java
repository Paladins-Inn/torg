/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The author of a change shows only if the editor may see the user profile (ADR-064, ADR-066).
 */
class ChangeAuthorsTest {
    private static final Authentication EDITOR = new TestingAuthenticationToken("syn-editor", "n/a");
    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final ChangeAuthors authors = new ChangeAuthors(profiles, mock(SecurityCallerFactory.class));

    @Test
    void onlyAVisibleProfileGivesItsName() {
        UUID visible = UUID.randomUUID();
        UUID hidden = UUID.randomUUID();
        when(profiles.get(eq(visible), any())).thenReturn(UserProfile.builder().id(visible).name("SYN Editor").build());
        when(profiles.get(eq(hidden), any())).thenThrow(new ProfileNotFoundException(hidden));

        assertThat(authors.name(visible, EDITOR)).isEqualTo("SYN Editor");
        assertThat(authors.name(hidden, EDITOR)).isNull();
        assertThat(authors.name(null, EDITOR)).isNull();
    }
}
