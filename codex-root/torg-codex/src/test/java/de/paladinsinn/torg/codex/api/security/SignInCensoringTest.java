/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruUserDetails;
import de.paladinsinn.security.NotLoggedInUserDetails;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityReferenceProcessor;
import de.paladinsinn.torg.codex.domain.markup.GameTokenProcessor;
import de.paladinsinn.torg.codex.domain.markup.MarkdownProcessor;
import de.paladinsinn.torg.codex.domain.markup.RawHtmlProcessor;
import de.paladinsinn.torg.codex.domain.markup.TorgMarkupService;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.drivethru.token.DrivethruToken;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Censoring proof of the one security context (ADR-064, constitution V and VIII): the same gated markup renders
 * differently for an anonymous visitor, an owner who signed in with the DriveThruRPG key, an OIDC user whose stored
 * DriveThruRPG key granted the ownership, and an editor or admin without ownership. The roles of the role catalogue
 * never unlock content; only {@code ROLE_<codex-id>} does.
 */
class SignInCensoringTest {
    private static final String GATED = "<IF:sourcebook-aysle>**Aysle** passage</IF><IF:!sourcebook-aysle>Upsell</IF>";
    private static final String UNLOCKED = "<strong>Aysle</strong> passage";
    private static final String TEASER = "Upsell";

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anonymousVisitorSeesTheTeaser() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken("key",
                NotLoggedInUserDetails.INSTANCE,
                List.of(new SimpleGrantedAuthority("ROLE_" + NotLoggedInUserDetails.FREE_PRODUCT_ID))));

        assertThat(render()).contains(TEASER).doesNotContain(UNLOCKED);
    }

    @Test
    void driveThruOwnerSeesTheGatedPassage() {
        DrivethruToken token = new DrivethruToken();
        SecurityContextHolder.getContext().setAuthentication(ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(token, List.of("sourcebook-aysle"))));

        assertThat(render()).contains(UNLOCKED).doesNotContain(TEASER);
    }

    @Test
    void oidcUserWithTheOwnershipOfTheStoredKeySeesTheGatedPassage() {
        SecurityContextHolder.getContext().setAuthentication(oidc(new SimpleGrantedAuthority("ROLE_sourcebook-aysle")));

        assertThat(render()).contains(UNLOCKED).doesNotContain(TEASER);
    }

    @Test
    void oidcSessionWithTheStoredKeySeesTheGatedPassageOnlyAfterTheLibraryMerged() {
        CodexReaderOidcAuthentication initial = CodexReaderOidcAuthentication.of(
                (OAuth2AuthenticationToken) oidc(new SimpleGrantedAuthority(CodexRoles.CHIEF_EDITOR)),
                new DriveThruUserDetails(new DrivethruToken(), List.of()));
        SecurityContextHolder.getContext().setAuthentication(initial);
        String before = render();

        SecurityContextHolder.getContext().setAuthentication(initial.withReaderDetails(
                new DriveThruUserDetails(new DrivethruToken(), List.of("sourcebook-aysle"))));
        String after = render();

        assertThat(before).as("sign-in completed, library still loading").contains(TEASER).doesNotContain(UNLOCKED);
        assertThat(after).as("after the merge of the background run").contains(UNLOCKED).doesNotContain(TEASER);
    }

    @Test
    void editorsAndAdminsWithoutOwnershipSeeTheTeaser() {
        for (Authentication authentication : List.of(
                oidc(new SimpleGrantedAuthority(CodexRoles.CHIEF_EDITOR)),
                oidc(new SimpleGrantedAuthority(CodexRoles.EDITOR_PREFIX + "sourcebook-aysle")),
                oidc(new SimpleGrantedAuthority(CodexRoles.ADMIN)))) {
            SecurityContextHolder.getContext().setAuthentication(authentication);

            assertThat(render()).as("%s", authentication.getAuthorities()).contains(TEASER).doesNotContain(UNLOCKED);
        }
    }

    @Test
    void theResolverDropsTheRolesOfTheRoleCatalogue() {
        SecurityContextHolder.getContext().setAuthentication(oidc(new SimpleGrantedAuthority(CodexRoles.CHIEF_EDITOR),
                new SimpleGrantedAuthority(CodexRoles.ADMIN),
                new SimpleGrantedAuthority(CodexRoles.EDITOR_PREFIX + "core-rulebook"),
                new SimpleGrantedAuthority("ROLE_deck-core")));

        assertThat(new ProductOwnershipResolver().resolve()).containsExactly("deck-core");
    }

    private static Authentication oidc(final GrantedAuthority... extra) {
        OidcIdToken id = new OidcIdToken("id", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("sub", "synthetic-subject", "iss", "https://issuer.example.test/realm"));
        List<GrantedAuthority> authorities = new ArrayList<>(List.of(extra));
        authorities.add(new UserProfileAuthority(UUID.fromString("00000000-0000-0000-0000-00000000000a")));
        return new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, id), authorities, "sso");
    }

    private static String render() {
        var conditional = new ConditionalBlockProcessor();
        var entities = new EntityReferenceProcessor();
        var rawHtml = new RawHtmlProcessor();
        var tokens = new GameTokenProcessor();
        var markdown = new MarkdownProcessor();
        TorgMarkupService pipeline = new TorgMarkupService(conditional, entities, rawHtml,
                new EntityBlockProcessor((area, slug) -> java.util.Optional.empty(), conditional, entities, rawHtml,
                        tokens, markdown), tokens, markdown);
        return new CurrentUserCensorFactory(new ProductOwnershipResolver(), pipeline).create().apply(GATED);
    }
}
