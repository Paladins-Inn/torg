/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.core.GrantedAuthority;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Only the exact role group paths below the parent group grant editorial roles (ADR-025).
 */
class EditorialRoleGroupsTest {

    private final EditorialRoleGroups groups = new EditorialRoleGroups("groups", "torg-codex");

    @Test
    void mapsTheChiefEditorAndThePublicationEditorGroups() {
        assertThat(roles(groups, "/torg-codex/chief-editor", "/torg-codex/editors/core-rulebook",
                "/torg-codex/editors/nile-empire"))
                .containsExactly("ROLE_CHIEF_EDITOR", "ROLE_EDITOR_core-rulebook", "ROLE_EDITOR_nile-empire");
    }

    @Test
    void grantsEachRoleOnce() {
        assertThat(roles(groups, "/torg-codex/chief-editor", "/torg-codex/chief-editor")).containsExactly("ROLE_CHIEF_EDITOR");
    }

    @Test
    void ignoresOtherPathsBareNamesAndDeeperGroups() {
        assertThat(roles(groups, "chief-editor", "editors/core-rulebook", "/chief-editor", "/other/chief-editor",
                "/torg-codex/chief-editor/x", "/torg-codex/Chief-Editor", "/torg-codex/editors/",
                "/torg-codex/editors", "/torg-codex/editors/core-rulebook/x", "/torg-codex/admin",
                "/torg-codex-x/chief-editor", " /torg-codex/chief-editor")).isEmpty();
    }

    @Test
    void keepsTheCodexIdExactly() {
        assertThat(roles(groups, "/torg-codex/editors/Core-Rulebook")).containsExactly("ROLE_EDITOR_Core-Rulebook");
    }

    @Test
    void ignoresMalformedClaims() {
        assertThat(groups.roles(Map.of())).isEmpty();
        assertThat(groups.roles(Map.of("groups", "/torg-codex/chief-editor"))).isEmpty();
        assertThat(groups.roles(Map.of("groups", Arrays.asList(Boolean.TRUE, 7, "/torg-codex/chief-editor"))))
                .extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_CHIEF_EDITOR");
    }

    @Test
    void readsTheConfiguredClaim() {
        var custom = new EditorialRoleGroups(" editorial-groups ", "torg-codex");

        assertThat(custom.claim()).isEqualTo("editorial-groups");
        assertThat(custom.roles(Map.of("editorial-groups", List.of("/torg-codex/chief-editor"))))
                .extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_CHIEF_EDITOR");
        assertThat(custom.roles(Map.of("groups", List.of("/torg-codex/chief-editor")))).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void fallsBackToTheDefaultClaim(final String claim) {
        assertThat(new EditorialRoleGroups(claim, "torg-codex").claim()).isEqualTo(EditorialRoleGroups.DEFAULT_CLAIM);
    }

    @Test
    void normalisesTheParentGroup() {
        var nested = new EditorialRoleGroups("groups", " /tenants/torg-codex/ ");

        assertThat(nested.parent()).isEqualTo("tenants/torg-codex");
        assertThat(roles(nested, "/tenants/torg-codex/chief-editor", "/torg-codex/chief-editor"))
                .containsExactly("ROLE_CHIEF_EDITOR");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " / ", "//"})
    void blankParentMeansTopLevelGroups(final String parent) {
        var topLevel = new EditorialRoleGroups("groups", parent);

        assertThat(topLevel.parent()).isEmpty();
        assertThat(roles(topLevel, "/chief-editor", "/editors/core-rulebook", "/torg-codex/chief-editor"))
                .containsExactly("ROLE_CHIEF_EDITOR", "ROLE_EDITOR_core-rulebook");
    }

    private static List<String> roles(final EditorialRoleGroups mapping, final String... groups) {
        return mapping.roles(Map.of("groups", List.of(groups))).stream().map(GrantedAuthority::getAuthority).toList();
    }
}
