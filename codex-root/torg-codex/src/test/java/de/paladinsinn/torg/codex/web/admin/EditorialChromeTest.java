/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.time.Instant;
import java.util.Arrays;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The admin chrome carries the sidebar navigation to every editable category (ADR-029) and the user name of the OIDC
 * sign-in (ADR-064).
 */
class EditorialChromeTest {
    private final WebNotificationSupport notifications = mock(WebNotificationSupport.class);
    private final EditorialChrome chrome = new EditorialChrome(notifications);
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static void signInWithOidc(final String preferredUsername) {
        var token = new OidcIdToken("id", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("sub", "synthetic-subject", "preferred_username", preferredUsername));
        var authorities = AuthorityUtils.createAuthorityList("OIDC_USER");
        SecurityContextHolder.getContext().setAuthentication(
                new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, token), authorities, "sso"));
    }

    @Test
    void aCategoryPageMarksItsCategoryAsCurrentInTheSidebar() {
        when(notifications.buildAdminToastRegion(request)).thenReturn(ToastRegionViewModel.empty());
        signInWithOidc("Quinn");

        var result = chrome.of("Spells", "spells", request);

        assertThat(result.title()).isEqualTo("Spells · Torg Codex Administration");
        assertThat(result.editor()).isEqualTo("Quinn");
        assertThat(result.areas()).filteredOn(EditorialViews.Option::checked)
                .containsExactly(new EditorialViews.Option("/admin/catalog/spells", "Spells", true));
    }

    @Test
    void aPageOutsideAnyCategoryOffersEveryCategoryWithoutMarkingOne() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("reader", null, "ROLE_x"));

        var result = chrome.of("Overview", request);

        assertThat(result.editor()).isNull();
        assertThat(result.areas()).isNotEmpty().noneMatch(EditorialViews.Option::checked);
    }

    @Test
    void cardDecksAreNotOfferedBecauseTheyHaveNoEditor() {
        var areas = EditorialChrome.areas(null);

        assertThat(areas).hasSize(CatalogArea.values().length - 1)
                .extracting(EditorialViews.Option::value)
                .doesNotContain("/admin/catalog/" + CatalogArea.DECK.slug())
                .containsAll(Arrays.stream(CatalogArea.values()).filter(area -> area != CatalogArea.DECK)
                        .map(area -> "/admin/catalog/" + area.slug()).toList());
    }

    @Test
    void chromeWithoutNavigationHasNoCategoriesAndCopiesTheGivenOnes() {
        var plain = new EditorialViews.Chrome("t", null, null, null);
        var nullAreas = new EditorialViews.Chrome("t", null, null, null, null);

        assertThat(plain.areas()).isEmpty();
        assertThat(nullAreas.areas()).isEmpty();
    }
}
