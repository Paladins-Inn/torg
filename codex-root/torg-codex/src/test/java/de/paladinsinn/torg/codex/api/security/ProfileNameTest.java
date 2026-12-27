/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.security.DriveThruReaderAuthentication;
import de.paladinsinn.security.DriveThruUserDetails;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The name on the profile button (ADR-024, ADR-064): the name of the user profile of the current request, and the user
 * name of the sign-in where no profile is readable. It never comes from the request.
 */
class ProfileNameTest {
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    private void context(final OwnProfiles own) {
        var context = new GenericWebApplicationContext();
        if (own != null) {
            context.registerBean(OwnProfiles.class, () -> own);
        }
        context.refresh();
        request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
    }

    @Test
    void withoutARequestAContextOrTheProfilesTheUserNameCounts() {
        assertThat(CodexAdministration.profileName("quinn")).isEqualTo("quinn");

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        assertThat(CodexAdministration.profileName("quinn")).isEqualTo("quinn");

        context(null);
        assertThat(CodexAdministration.profileName("quinn")).isEqualTo("quinn");
    }

    @Test
    void theHistoryBelongsToTheProfileOrToTheSessionOfTheKey() {
        assertThat(CodexAdministration.historyOwner()).as("a visitor").isNull();

        SecurityContextHolder.getContext().setAuthentication(SignInFixtures.oidc(CodexRoles.CHIEF_EDITOR));
        String profile = CodexAdministration.historyOwner();
        assertThat(profile).isNotBlank().isEqualTo(CodexAdministration.historyOwner());

        DriveThruReaderAuthentication reader = mock(DriveThruReaderAuthentication.class);
        when(reader.isAuthenticated()).thenReturn(true);
        when(reader.readerDetails()).thenReturn(mock(DriveThruUserDetails.class));
        SecurityContextHolder.getContext().setAuthentication(reader);
        assertThat(CodexAdministration.historyOwner()).as("outside a request").isNull();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        assertThat(CodexAdministration.historyOwner()).as("without a session").isNull();
        request.getSession(true);
        assertThat(CodexAdministration.historyOwner()).isNotBlank().isNotEqualTo(profile)
                .isEqualTo(CodexAdministration.historyOwner());
    }

    @Test
    void theMenuShowsTheNameOfTheProfile() {
        OwnProfiles own = mock(OwnProfiles.class);
        when(own.displayName(any(), anyString())).thenReturn("Quinn Example");
        context(own);
        request.setParameter("name", "Name of the request");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        SecurityContextHolder.getContext().setAuthentication(SignInFixtures.oidc(CodexRoles.CHIEF_EDITOR));

        assertThat(CodexAdministration.menu().userName()).isEqualTo("Quinn Example");
        assertThat(CodexAdministration.menu().editorial()).isEqualTo("/admin");
    }
}
