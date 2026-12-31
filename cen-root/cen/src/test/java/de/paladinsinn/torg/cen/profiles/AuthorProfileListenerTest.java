/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.profiles;

import de.paladinsinn.torg.cen.application.port.in.ArticleAuthorCommand;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The names of the authors and the user profiles (ADR-064, ADR-071): the display name of a profile is the name of an
 * author, a renamed profile renames its entries, and a purged profile keeps them without its reference.
 */
class AuthorProfileListenerTest {
    private static final UUID PROFILE = new UUID(0, 1);

    @Test
    void aRenameAndAPurgeReachTheAuthors() {
        ArticleAuthorCommand authors = mock(ArticleAuthorCommand.class);
        AuthorProfileListener listener = new AuthorProfileListener(authors);

        listener.renamed(new UserProfileRenamed(PROFILE, "SYN New", null, Instant.EPOCH));
        listener.beforePurge(PROFILE);

        verify(authors).profileRenamed(PROFILE, "SYN New");
        verify(authors).profilePurged(PROFILE);
    }

    @Test
    void theDisplayNameOfAProfileNamesTheAuthor() {
        UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
        UserProfile named = mock(UserProfile.class);
        when(named.getName()).thenReturn("SYN Editor");
        UserProfile blank = mock(UserProfile.class);
        when(blank.getName()).thenReturn(" ");
        UUID blankId = new UUID(0, 2);
        when(profiles.findById(PROFILE)).thenReturn(Optional.of(named));
        when(profiles.findById(blankId)).thenReturn(Optional.of(blank));
        ProfileEditorNames names = new ProfileEditorNames(profiles);

        assertThat(names.displayName(PROFILE)).contains("SYN Editor");
        assertThat(names.displayName(blankId)).isEmpty();
        assertThat(names.displayName(new UUID(0, 3))).isEmpty();
    }
}
