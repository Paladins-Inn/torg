/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * The button <strong>Edit</strong> of the reader pages (ADR-025): editors and chief editors see it on the page and on the
 * purchase teaser of an entry. It depends only on the role. Other readers get neither the button nor the ID of the
 * entry, and the teaser keeps hiding the protected text.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
@Sql(scripts = "/sql/catalog-drm-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/catalog-drm-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class CatalogEditButtonTest {
    private static final String READABLE = "/cosms/drm-cosm";
    private static final String READABLE_ID = "d7a00000-0001-4000-8000-000000000001";
    private static final String TEASER = "/cosms/drm-cosm-aysle";
    private static final String TEASER_ID = "d7a00000-0001-4000-8000-000000000002";
    private static final String BUTTON = "<i class=\"bi bi-pencil me-1\" aria-hidden=\"true\"></i>Edit</a>";
    private static final UUID PROFILE = UUID.fromString("00000000-0000-0000-0000-0000000000b1");

    private static final RequestPostProcessor EDITOR = signedIn("ROLE_EDITOR_sourcebook-aysle", true);
    private static final RequestPostProcessor CHIEF_EDITOR = signedIn("ROLE_CHIEF_EDITOR", true);
    private static final RequestPostProcessor OWNER = signedIn("ROLE_sourcebook-aysle", true);
    private static final RequestPostProcessor DRIVETHRU = signedIn("ROLE_sourcebook-aysle", false);
    private static final RequestPostProcessor EDITOR_WITHOUT_PROFILE = signedIn("ROLE_EDITOR_sourcebook-aysle", false);

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    /** An OIDC sign-in with a user profile; without a profile, a plain sign-in like the one with the DriveThruRPG key. */
    private static RequestPostProcessor signedIn(final String role, final boolean withProfile) {
        var authorities = authorities(role, withProfile);
        return withProfile ? authentication(oidc(authorities)) : user("edit-button-reader").authorities(authorities);
    }

    private static List<GrantedAuthority> authorities(final String role, final boolean withProfile) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(role));
        if (withProfile) {
            authorities.add(new UserProfileAuthority(PROFILE));
        }
        return authorities;
    }

    private static OAuth2AuthenticationToken oidc(final List<GrantedAuthority> authorities) {
        var token = new OidcIdToken("id", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("sub", "synthetic-subject", "iss", "https://issuer.example.test/realm"));
        return new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, token), authorities, "sso");
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    }

    private String page(final String path, final RequestPostProcessor reader) throws Exception {
        var request = reader == null ? get(path) : get(path).with(reader);
        return mockMvc.perform(request).andReturn().getResponse().getContentAsString();
    }

    @Test
    void anEditorSeesTheButtonOnTheEntryPage() throws Exception {
        String html = page(READABLE, EDITOR);

        assertThat(html).contains("href=\"/admin/catalog/cosms/" + READABLE_ID + "\"", BUTTON);
    }

    @Test
    void aChiefEditorSeesTheButtonOnTheEntryPage() throws Exception {
        assertThat(page(READABLE, CHIEF_EDITOR)).contains("href=\"/admin/catalog/cosms/" + READABLE_ID + "\"", BUTTON);
    }

    @Test
    void anEditorSeesTheButtonOnThePurchaseTeaserWithoutTheProtectedText() throws Exception {
        String html = page(TEASER, EDITOR);

        assertThat(html).contains("Purchase Required", "href=\"/admin/catalog/cosms/" + TEASER_ID + "\"", BUTTON)
                .doesNotContain("DRM-AYSLE-OWNER-ONLY");
    }

    @Test
    void theTeaserOfAnEditorShowsTheSamePurchaseOfferAsTheTeaserOfAnonymousReaders() throws Exception {
        String anonymous = page(TEASER, null);
        String editor = page(TEASER, EDITOR);

        assertThat(anonymous).contains("Purchase Required").doesNotContain("/admin/catalog/", TEASER_ID);
        assertThat(editor.replace(BUTTON, "")).contains("Purchase Required", "sourcebook-aysle");
        assertThat(editor).doesNotContain("DRM-AYSLE-OWNER-ONLY");
    }

    @ParameterizedTest
    @ValueSource(strings = {READABLE, TEASER})
    void anonymousReadersGetNeitherTheButtonNorTheId(final String path) throws Exception {
        String html = page(path, null);

        assertThat(html).doesNotContain(BUTTON, "/admin/catalog/", READABLE_ID, TEASER_ID);
    }

    @ParameterizedTest
    @ValueSource(strings = {READABLE, TEASER})
    void ownersAndDriveThruSignInsGetNeitherTheButtonNorTheId(final String path) throws Exception {
        for (RequestPostProcessor reader : List.of(OWNER, DRIVETHRU, EDITOR_WITHOUT_PROFILE)) {
            String html = page(path, reader);

            assertThat(html).doesNotContain(BUTTON, "/admin/catalog/", READABLE_ID, TEASER_ID);
        }
    }

    @Test
    void aCardDeckHasNoButtonOnItsTeaser() {
        var mapper = new CodexViewMapper(mock(CurrentUserCensorFactory.class));
        var chief = oidc(authorities("ROLE_CHIEF_EDITOR", true));

        var deck = mapper.toTeaserViewModel(
                new CatalogDetailResult.ReferenceTeaser(CatalogArea.DECK, UUID.randomUUID(), "SYN deck", List.of()), chief);
        var spell = mapper.toTeaserViewModel(
                new CatalogDetailResult.ReferenceTeaser(CatalogArea.SPELL, UUID.randomUUID(), "SYN spell", List.of()),
                chief);

        assertThat(deck.editUrl()).isNull();
        assertThat(spell.editUrl()).startsWith("/admin/catalog/spells/");
    }
}
