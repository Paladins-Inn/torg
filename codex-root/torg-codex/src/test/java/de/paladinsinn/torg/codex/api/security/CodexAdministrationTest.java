/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.UserProfileWebSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import de.paladinsinn.torg.codex.systeminformation.CodexSystemInformationCallers;
import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The menu group <b>Administration</b> and the user menu of the reader layout (ADR-064): every entry only for the roles
 * of the caller, nothing for readers and anonymous visitors, and the list of the profiles for admins and, with the
 * lean list of the Torg Codex ({@code profile-list-roles: [chief-editor]}), for chief editors.
 */
class CodexAdministrationTest {
    private static final UserProfileWebSettings WEB = new UserProfileWebSettings("/user-profile",
            "codex/layout/userProfile", "/admin/oauth2/authorization/sso", "X-API-Key", "/codex link", 20);
    private final ProfileAccess access = new ProfileAccess(new RolePolicy(SignInFixtures.CATALOGUE,
            Map.of("admin", List.of("admin", "chief-editor", "editors/*"), "chief-editor", List.of("editors/*")),
            List.of("admin"), "admin", List.of("chief-editor")));
    private final SecurityCallerFactory callers = new SecurityCallerFactory(SignInFixtures.CATALOGUE);

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void adminSeesProfilesAndSystemInformation() {
        var menu = CodexAdministration.menu(SignInFixtures.oidc(CodexRoles.ADMIN), WEB, access, callers, auth -> true);

        assertThat(menu.administration()).isTrue();
        assertThat(menu.profiles()).isEqualTo("/user-profile");
        assertThat(menu.systemInformation()).isEqualTo("/admin/system-information");
        assertThat(menu.editorial()).isNull();
        assertThat(menu.ownProfile()).isEqualTo("/user-profile/me");
        assertThat(menu.userName()).isEqualTo("quinn");
        assertThat(menu.ssoSignIn()).isNull();
    }

    @Test
    void chiefEditorSeesTheLeanProfileListAndTheEditorialLink() {
        var menu = CodexAdministration.menu(SignInFixtures.oidc(CodexRoles.CHIEF_EDITOR), WEB, access, callers,
                auth -> false);

        assertThat(menu.administration()).isTrue();
        assertThat(menu.profiles()).isEqualTo("/user-profile");
        assertThat(menu.systemInformation()).isNull();
        assertThat(menu.editorial()).isEqualTo("/admin");
        assertThat(new CodexAdministration.Menu(null, "/admin/system-information", null, null, null, null)
                .administration()).isTrue();
    }

    @Test
    void oidcUserWithoutRolesHasOnlyTheUserMenu() {
        var menu = CodexAdministration.menu(SignInFixtures.oidc(), WEB, access, callers, auth -> false);

        assertThat(menu.administration()).isFalse();
        assertThat(menu.ownProfile()).isEqualTo("/user-profile/me");
    }

    @Test
    void withoutTheProfilePagesOrTheProfileThereIsNoProfileLink() {
        assertThat(CodexAdministration.menu(SignInFixtures.oidc(CodexRoles.ADMIN), null, null, null, auth -> false)
                .profiles()).isNull();
        assertThat(CodexAdministration.menu(SignInFixtures.oidc(Map.of(), false, CodexRoles.ADMIN), WEB, access,
                callers, auth -> false).ownProfile()).isNull();
        assertThat(CodexAdministration.menu(SignInFixtures.oidc(CodexRoles.ADMIN), WEB, null, callers, auth -> false)
                .profiles()).isNull();
        assertThat(CodexAdministration.menu(SignInFixtures.oidc(CodexRoles.ADMIN), WEB, access, null, auth -> false)
                .profiles()).isNull();
    }

    @Test
    void readersAndAnonymousVisitorsGetOnlyTheSignIn() {
        var reader = CodexAdministration.menu(new TestingAuthenticationToken("reader", null, CodexRoles.ADMIN), WEB,
                access, callers, auth -> true);

        assertThat(reader).isEqualTo(new CodexAdministration.Menu(null, null, null, null, null,
                "/admin/oauth2/authorization/sso"));
        assertThat(CodexAdministration.menu(null, null, access, callers, auth -> true))
                .isEqualTo(CodexAdministration.Menu.NONE);
    }

    @Test
    void outsideARequestOrWithoutContextTheMenuIsEmpty() {
        assertThat(CodexAdministration.menu()).isEqualTo(CodexAdministration.Menu.NONE);

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        assertThat(CodexAdministration.menu()).isEqualTo(CodexAdministration.Menu.NONE);
    }

    @Test
    void theBeansOfTheRequestDecide() {
        var context = new GenericWebApplicationContext();
        context.registerBean(UserProfileWebSettings.class, () -> WEB);
        context.refresh();
        var request = new MockHttpServletRequest();
        request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(CodexAdministration.menu().ssoSignIn()).isEqualTo("/admin/oauth2/authorization/sso");
    }

    @Test
    void theSystemInformationEntryFollowsTheAdminAuthority() {
        var properties = new TorgSystemInformationProperties();
        properties.setAdminAuthority(CodexRoles.ADMIN);
        var context = new GenericWebApplicationContext();
        context.registerBean(CodexSystemInformationCallers.class, () -> new CodexSystemInformationCallers(properties));
        context.refresh();
        var request = new MockHttpServletRequest();
        request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            SecurityContextHolder.getContext().setAuthentication(SignInFixtures.oidc(CodexRoles.ADMIN));
            assertThat(CodexAdministration.menu().systemInformation()).isEqualTo("/admin/system-information");
            SecurityContextHolder.getContext().setAuthentication(SignInFixtures.oidc(CodexRoles.CHIEF_EDITOR));
            assertThat(CodexAdministration.menu().systemInformation()).isNull();
            assertThat(CodexAdministration.menu().editorial()).isEqualTo("/admin");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void withoutTheSystemInformationTheEntryIsHidden() {
        var context = new GenericWebApplicationContext();
        context.refresh();
        var request = new MockHttpServletRequest();
        request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            SecurityContextHolder.getContext().setAuthentication(SignInFixtures.oidc(CodexRoles.ADMIN));
            assertThat(CodexAdministration.menu().systemInformation()).isNull();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
