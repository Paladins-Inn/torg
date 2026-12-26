/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension.FragmentViewer;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension.ProfilePageFragment;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The fragments of a profile extension for one viewer (ADR-064): the default keeps the rule of the public flag, and the
 * viewer carries copies of the roles of the viewer and of the shown profile.
 */
class ProfileExtensionFragmentViewerTest {
    private static final ProfilePageFragment PUBLIC = new ProfilePageFragment("public", "app/public", "k.public", true);
    private static final ProfilePageFragment MANAGED = new ProfilePageFragment("managed", "app/managed", "k.managed");

    private static ProfileExtension oldExtension() {
        return new ProfileExtension() {
            @Override
            public List<Violation> violationsOf(final UserProfile profile, final ProfileAttributeDefinition definition,
                                                final String value) {
                return List.of();
            }

            @Override
            public List<ProfilePageFragment> fragments() {
                return List.of(PUBLIC, MANAGED);
            }
        };
    }

    @Test
    void theDefaultShowsThePublicFragmentsToEveryoneAndAllToWhoManagesTheProfile() {
        ProfileExtension extension = oldExtension();

        assertThat(extension.fragments(new FragmentViewer(false, false, Set.of(), Set.of("commander"))))
                .containsExactly(PUBLIC);
        assertThat(extension.fragments(new FragmentViewer(true, true, Set.of("handler"), Set.of())))
                .containsExactly(PUBLIC, MANAGED);
    }

    @Test
    void anExtensionWithoutFragmentsShowsNoneToAnyViewer() {
        ProfileExtension extension = (profile, definition, value) -> List.of();

        assertThat(extension.fragments(new FragmentViewer(true, true, Set.of("admin"), Set.of("admin")))).isEmpty();
    }

    @Test
    void theViewerCopiesTheRolesAndCountsMissingRolesAsNone() {
        Set<String> viewerRoles = new HashSet<>(Set.of("orga"));
        Set<String> profileRoles = new HashSet<>(Set.of("commander"));
        FragmentViewer viewer = new FragmentViewer(false, false, viewerRoles, profileRoles);
        viewerRoles.add("admin");
        profileRoles.clear();

        assertThat(viewer.viewerHas("orga")).isTrue();
        assertThat(viewer.viewerHas("admin")).isFalse();
        assertThat(viewer.profileHas("commander")).isTrue();
        assertThat(viewer.owner()).isFalse();
        assertThat(viewer.manages()).isFalse();

        FragmentViewer anonymous = new FragmentViewer(false, false, null, null);
        assertThat(anonymous.viewerRoles()).isEmpty();
        assertThat(anonymous.profileRoles()).isEmpty();
        assertThat(anonymous.profileHas("commander")).isFalse();
    }
}
