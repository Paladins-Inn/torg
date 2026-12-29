/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.security.authentication.TestingAuthenticationToken;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The author of a change shows only to an editor who sees the user profile (ADR-053, ADR-064, ADR-066). */
class EditorialAuthorsTest {
    private static final UUID ACTOR = new UUID(1, 1);
    private static final TestingAuthenticationToken EDITOR = new TestingAuthenticationToken("editor", "x");

    private final DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
    private final EditorialAuthors authors = new EditorialAuthors(beans.getBeanProvider(UserProfileQuery.class),
            beans.getBeanProvider(SecurityCallerFactory.class));

    @Test
    void theProfileDecidesWhetherTheAuthorShows() {
        assertThat(authors.find(ACTOR, EDITOR)).as("without user profiles").isEmpty();
        UserProfileQuery query = mock(UserProfileQuery.class);
        beans.registerSingleton("query", query);
        assertThat(authors.find(ACTOR, EDITOR)).as("without callers").isEmpty();
        SecurityCallerFactory callers = mock(SecurityCallerFactory.class);
        when(callers.from(any())).thenReturn(SecurityCaller.anonymous());
        beans.registerSingleton("callers", callers);
        UserProfile profile = mock(UserProfile.class);
        when(query.get(ACTOR, SecurityCaller.anonymous())).thenReturn(profile);

        assertThat(authors.find(ACTOR, EDITOR)).contains(profile);
        assertThat(authors.find(null, EDITOR)).as("a job").isEmpty();
        when(query.get(ACTOR, SecurityCaller.anonymous())).thenThrow(new ProfileNotFoundException(ACTOR));
        assertThat(authors.find(ACTOR, EDITOR)).as("a hidden profile").isEmpty();
    }
}
