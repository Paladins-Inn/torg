/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * SPI of an application for its profile extensions (ADR-064): it checks the references and other rules of the
 * attributes, and it adds fragments or tabs to the profile pages. Example: the DCIS checks that the attribute of the
 * factions names known factions.
 */
public interface ProfileExtension {
    /**
     * @param profile    the profile after the change.
     * @param definition the definition of a set attribute.
     * @param value      the value of the attribute.
     * @return the violations of the rules of the application; empty if the value is valid or not of its concern.
     */
    List<Violation> violationsOf(UserProfile profile, ProfileAttributeDefinition definition, String value);

    /**
     * @return the fragments that the application adds to the profile pages; none by default.
     */
    default List<ProfilePageFragment> fragments() {
        return List.of();
    }

    /**
     * The fragments that one viewer sees on one profile. The default keeps the rule of {@link #fragments()}: a public
     * fragment shows to every viewer who sees the profile, the other fragments only to the viewers who manage it. An
     * application overrides this method to decide by the roles of the viewer and of the shown profile instead (opt-in,
     * ADR-064); then the flag {@link ProfilePageFragment#publicTab()} of its fragments is not read.
     *
     * @param viewer the viewer and the shown profile.
     * @return the fragments that the viewer sees on the profile; a subset of {@link #fragments()}.
     */
    default List<ProfilePageFragment> fragments(final FragmentViewer viewer) {
        return fragments().stream().filter(fragment -> viewer.manages() || fragment.publicTab()).toList();
    }

    /**
     * @return the additional filter and sort key of the profile list; none by default. The first extension with a key
     *         gives it.
     */
    default Optional<ProfileListKey> listKey() {
        return Optional.empty();
    }

    /**
     * The viewer of a profile page and the shown profile, for the decision which fragments show.
     *
     * @param owner        whether the viewer owns the shown profile.
     * @param manages      whether the viewer manages the shown profile: the owner, an admin, or a manager.
     * @param viewerRoles  the roles of the viewer; empty for an anonymous viewer.
     * @param profileRoles the roles of the shown profile.
     */
    record FragmentViewer(boolean owner, boolean manages, Set<String> viewerRoles, Set<String> profileRoles) {
        /**
         * Copies the roles; {@code null} counts as no role.
         */
        public FragmentViewer {
            viewerRoles = viewerRoles == null ? Set.of() : Set.copyOf(viewerRoles);
            profileRoles = profileRoles == null ? Set.of() : Set.copyOf(profileRoles);
        }

        /**
         * @param role a role.
         * @return whether the viewer has the role.
         */
        public boolean viewerHas(final String role) {
            return viewerRoles.contains(role);
        }

        /**
         * @param role a role.
         * @return whether the shown profile has the role.
         */
        public boolean profileHas(final String role) {
            return profileRoles.contains(role);
        }
    }

    /**
     * A fragment of a profile page.
     *
     * @param tab       the id of the tab, or of the section, that shows the fragment.
     * @param template  the name of the JTE template of the fragment.
     * @param labelKey  the message key of its label.
     * @param publicTab whether every viewer who sees the profile sees the tab; otherwise only who manages it.
     */
    record ProfilePageFragment(String tab, String template, String labelKey, boolean publicTab) {
        /**
         * A tab for the viewers who manage the profile.
         *
         * @param tab      the id of the tab, or of the section, that shows the fragment.
         * @param template the name of the JTE template of the fragment.
         * @param labelKey the message key of its label.
         */
        public ProfilePageFragment(final String tab, final String template, final String labelKey) {
            this(tab, template, labelKey, false);
        }
    }
}
