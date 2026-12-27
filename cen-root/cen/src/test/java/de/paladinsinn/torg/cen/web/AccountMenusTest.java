/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.security.web.MessageHistoryOwner;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.DefaultCsrfToken;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The links of the banner for a signed-in user (ADR-065): each role shows only its own pages, and a reader sees none.
 */
class AccountMenusTest {
    private final OwnProfiles profiles = mock(OwnProfiles.class);
    private final AccountMenus menus = new AccountMenus(new EditorCallerFactory(new FactionCatalogue(
            List.of("delphi-council", "synthetic-faction"))), profiles);

    private AccountMenu menu(final String faction, final String... authorities) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/cen/");
        request.setContextPath("/cen");
        request.setAttribute(CsrfToken.class.getName(), new DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "syn"));
        if (authorities.length > 0) {
            request.setUserPrincipal(new TestingAuthenticationToken("syn", null, authorities));
        }
        return menus.of(request, WebTestTexts.texts().forLocale(Locale.UK), faction);
    }

    @Test
    void anEditorSeesTheWorkListOfAnOwnFactionAndTheSignOut() {
        AccountMenu menu = menu("synthetic-faction", "ROLE_EDITOR_synthetic-faction");

        assertThat(menu.links()).containsExactly(
                new AccountMenu.Link("/cen/editor?faction=synthetic-faction", "Work list"));
        assertThat(menu).extracting(AccountMenu::logoutUrl, AccountMenu::csrfName, AccountMenu::csrfToken)
                .containsExactly("/cen/logout", "_csrf", "syn");
        // the work list of a foreign faction does not exist for the editor
        assertThat(menu("delphi-council", "ROLE_EDITOR_synthetic-faction").links())
                .containsExactly(new AccountMenu.Link("/cen/editor", "Work list"));
    }

    @Test
    void anAdministratorSeesTheAdminPagesAndBothRolesSeeBoth() {
        assertThat(menu("delphi-council", "ROLE_ADMIN").links()).containsExactly(
                new AccountMenu.Link("/cen/admin/system-information", "System information"),
                new AccountMenu.Link("/cen/user-profile", "User profiles"));
        assertThat(menu("delphi-council", "ROLE_ADMIN", "ROLE_EDITOR").links())
                .extracting(AccountMenu.Link::label).containsExactly("Work list", "System information", "User profiles");
    }

    @Test
    void everyUserWithAProfileSeesItsNameAlsoWithoutARole() {
        when(profiles.displayName(any(), any())).thenReturn("SYN Name");

        AccountMenu menu = menu("delphi-council", "ROLE_READER");
        assertThat(menu.links()).isEmpty();
        assertThat(menu.profile()).isEqualTo(new AccountMenu.Link("/cen/user-profile/me", "SYN Name"));
        assertThat(menu.logoutUrl()).isEqualTo("/cen/logout");
    }

    @Test
    void theHistoryOfTheMessagesBelongsToTheProfileOfTheLogin() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(CsrfToken.class.getName(), new DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "syn"));
        UUID profile = new UUID(0, 1);
        request.setUserPrincipal(new TestingAuthenticationToken("syn", null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new UserProfileAuthority(profile))));

        assertThat(menus.of(request, WebTestTexts.texts().forLocale(Locale.UK), "delphi-council").historyOwner())
                .isEqualTo(MessageHistoryOwner.ofProfile("torg.cen", profile)).doesNotContain(profile.toString());
        assertThat(menu("delphi-council", "ROLE_ADMIN").historyOwner()).isNull();
    }

    @Test
    void aReaderAndAUserWithoutARoleSeeNoMenu() {
        assertThat(menu("delphi-council")).isNull();
        assertThat(menu("delphi-council", "ROLE_READER")).isNull();
    }
}
