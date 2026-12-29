/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security;

import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileListKey;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.securitytest.SecurityValueEntity;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** The additional key "team" of a synthetic application: two teams, whose labels sort against their values. */
public final class TestListKey implements ProfileListKey, ProfileExtension {
    /** The labels of the profiles that a test shows. */
    public final Map<UUID, List<String>> labels = new HashMap<>();
    /** The last answer to the question whether the viewer lists every profile. */
    public Boolean everyProfile;

    @Override
    public Optional<ProfileListKey> listKey() {
        return Optional.of(this);
    }

    @Override
    public List<Violation> violationsOf(final UserProfile profile, final ProfileAttributeDefinition definition,
                                        final String value) {
        return List.of();
    }

    @Override
    public String parameter() {
        return "team";
    }

    @Override
    public String labelKey() {
        return "test.team";
    }

    @Override
    public String allKey() {
        return "test.teams";
    }

    @Override
    public String role() {
        return "player";
    }

    @Override
    public Class<?> entity() {
        return SecurityValueEntity.class;
    }

    @Override
    public String profileField() {
        return "owner";
    }

    @Override
    public String valueField() {
        return "content";
    }

    @Override
    public List<Choice> choices(final boolean every, final String selected) {
        everyProfile = every;
        return List.of(new Choice("z", "Alpha team"), new Choice("a", "Beta team"));
    }

    @Override
    public Map<UUID, List<String>> labels(final Collection<UUID> profiles) {
        Map<UUID, List<String>> result = new HashMap<>(labels);
        result.keySet().retainAll(profiles);
        return result;
    }
}
