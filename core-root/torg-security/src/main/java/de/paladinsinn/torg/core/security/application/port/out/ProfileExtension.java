/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;

import java.util.List;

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
     * A fragment of a profile page.
     *
     * @param tab      the id of the tab, or of the section, that shows the fragment.
     * @param template the name of the JTE template of the fragment.
     * @param labelKey the message key of its label.
     */
    record ProfilePageFragment(String tab, String template, String labelKey) {
    }
}
