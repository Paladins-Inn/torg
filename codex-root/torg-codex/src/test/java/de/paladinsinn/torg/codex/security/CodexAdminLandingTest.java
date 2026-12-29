/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.torg.codex.api.security.CodexRoles;
import de.paladinsinn.torg.codex.web.admin.EditorialCatalogController;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * The home of the admin surface {@code /admin} of the Torg Codex (ADR-025, ADR-064): the list of the user profiles for
 * an admin and the editorial catalog for an editor.
 */
class CodexAdminLandingTest {
    private static final String PROFILES = "/user-profile";

    private static Authentication oidc(final String... roles) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(role));
        }
        authorities.add(new UserProfileAuthority(UUID.fromString("00000000-0000-0000-0000-0000000000b2")));
        var token = new OidcIdToken("id", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("sub", "synthetic", "iss", "https://issuer.example.test/realm"));
        return new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, token), authorities, "sso");
    }

    @Test
    void anAdminGoesToTheProfilesAndAnEditorToTheCatalog() {
        var controller = new EditorialCatalogController(null, null, null, null);

        assertThat(controller.home(oidc(CodexRoles.ADMIN), PROFILES)).isEqualTo("redirect:" + PROFILES);
        assertThat(controller.home(oidc(CodexRoles.CHIEF_EDITOR), PROFILES))
                .isEqualTo("redirect:/admin/catalog/spells");
    }

    @Test
    void aRequestNeverChoosesTheTargetOfTheRedirect() throws Exception {
        var context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(WebMvc.class);
        context.refresh();
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String evil = "https://evil.example.test";

        for (String user : List.of(CodexRoles.ADMIN, CodexRoles.CHIEF_EDITOR)) {
            String target = mvc.perform(get("/admin").principal(oidc(user)).param("profilePages", evil)
                            .param("torg.security.web.base-path", evil).header("profilePages", evil)
                            .requestAttr("profilePages", evil))
                    .andReturn().getResponse().getRedirectedUrl();
            assertThat(target).isEqualTo(CodexRoles.ADMIN.equals(user) ? PROFILES : "/admin/catalog/spells");
        }
    }

    /** The argument resolvers of Spring MVC, which read the configuration for the controller. */
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    static class WebMvc {
        @Bean
        EditorialCatalogController controller() {
            return new EditorialCatalogController(null, null, null, null);
        }
    }
}
