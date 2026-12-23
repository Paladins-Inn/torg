/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Guards {@link GatedResourceController}: free-tier access without a session, 403 for a
 * publication the caller does not own, 200 with the correct content type once owned (including a
 * nested sub-directory asset), and 404 for both an unknown file and a path-traversal attempt
 * (ADR-031).
 *
 * <p>The {@code 200} assertions below read tiny synthetic fixtures committed under
 * {@code src/test/resources/gated/**} rather than production artwork, because
 * {@code src/main/resources/gated/} is git-ignored proprietary content (ADR-032) and is therefore
 * absent in a clean public checkout.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class GatedResourceControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void anonymousCallerCanReadFreeTierCoreRulebookAsset() throws Exception {
        mockMvc.perform(get("/gated/core-rulebook/test-asset.webp"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/webp"));
    }

    @Test
    void anonymousCallerIsForbiddenForUnownedPublication() throws Exception {
        mockMvc.perform(get("/gated/sourcebook-aysle/sourcebook-aysle-70.webp"))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerCanReadTheirPublicationAssetIncludingNestedSubdirectories() throws Exception {
        RequestPostProcessor ayslesOwner = user("gated-aysle-owner")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_sourcebook-aysle")));
        mockMvc.perform(get("/gated/sourcebook-aysle/test-asset.webp").with(ayslesOwner))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/webp"));

        RequestPostProcessor magicItemsOwner = user("gated-magic-items-owner")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_deck-magic-items")));
        mockMvc.perform(get("/gated/deck-magic-items/items/test-asset.webp").with(magicItemsOwner))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/webp"));
    }

    @Test
    void ownedPublicationWithUnknownFileNameIsNotFound() throws Exception {
        RequestPostProcessor ayslesOwner = user("gated-aysle-owner-2")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_sourcebook-aysle")));
        mockMvc.perform(get("/gated/sourcebook-aysle/no-such-file.webp").with(ayslesOwner))
                .andExpect(status().isNotFound());
    }

    @Test
    void pathTraversalAttemptIsRejectedBeforeReachingTheController() throws Exception {
        // Spring Security's HTTP firewall rejects ".." URI segments outright (400) before
        // dispatch, so the controller's own allow-list regex is never even reached here.
        RequestPostProcessor ayslesOwner = user("gated-aysle-owner-3")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_sourcebook-aysle")));
        mockMvc.perform(get("/gated/sourcebook-aysle/../../../../etc/passwd").with(ayslesOwner))
                .andExpect(status().isBadRequest());
    }

    @Test
    void malformedSlugIsRejectedAsNotFoundByTheControllersOwnAllowList() throws Exception {
        mockMvc.perform(get("/gated/UPPERCASE_SLUG/file.webp"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deeplyNestedRelativePathPassesTheAllowListWithoutOverflowingTheStack() throws Exception {
        // 4,000 path segments (about 8 KB) overflowed the stack of the former recursive allow-list pattern.
        mockMvc.perform(get("/gated/sourcebook-aysle" + "/a".repeat(4_000) + ".webp"))
                .andExpect(status().isForbidden());
    }

    @Test
    void malformedRelativePathIsRejectedAsNotFoundByTheControllersOwnAllowList() throws Exception {
        RequestPostProcessor ayslesOwner = user("gated-aysle-owner-4")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_sourcebook-aysle")));
        mockMvc.perform(get("/gated/sourcebook-aysle/UPPERCASE-NOT-ALLOWED.webp").with(ayslesOwner))
                .andExpect(status().isNotFound());
    }
}
