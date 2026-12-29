/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension.FragmentViewer;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension.ProfilePageFragment;
import de.paladinsinn.torg.core.security.application.port.out.ProfileListKey;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The tabs of the DCIS on the shared profile pages (ADR-056, ADR-064): the Operatives tab for every viewer who sees the
 * profile, the blacklist for the viewers who manage it, the tabs of a commander only on a commander profile (Missions
 * and Reports also for the orga), and no rules for extension fields.
 */
class DcisProfileExtensionTest {
    private final DcisProfileExtension extension = new DcisProfileExtension();

    @Test
    void theTabsOfTheDcisAreFragmentsOfTheSharedPages() {
        assertThat(extension.fragments()).containsExactly(
                new ProfilePageFragment("operatives", "dcis/profile/operativesTab", "detail.tab.operatives", true),
                new ProfilePageFragment("briefings", "dcis/profile/briefingsTab", "detail.tab.missions", false),
                new ProfilePageFragment("reports", "dcis/profile/reportsTab", "detail.tab.reports", false),
                new ProfilePageFragment("blacklist", "dcis/profile/blacklistTab", "userProfiles.blacklist", false),
                new ProfilePageFragment("commander-factions", "dcis/profile/commanderFactionsTab",
                        "userProfiles.commanderFactions.tab", true));
    }

    @Test
    void theTabsOfACommanderShowOnlyOnACommanderProfileAndTheOrgaReadsItsMissionsAndReports() {
        Set<String> commander = Set.of("commander");

        assertThat(tabs(new FragmentViewer(false, false, Set.of(), commander)))
                .as("public like the profile").containsExactly("operatives", "commander-factions");
        assertThat(tabs(new FragmentViewer(false, false, Set.of("orga"), commander)))
                .containsExactly("operatives", "briefings", "reports", "commander-factions");
        assertThat(tabs(new FragmentViewer(false, true, Set.of("judge"), commander)))
                .containsExactly("operatives", "briefings", "reports", "blacklist", "commander-factions");
        assertThat(tabs(new FragmentViewer(true, true, Set.of("handler"), Set.of("handler"))))
                .containsExactly("operatives", "blacklist");
        assertThat(tabs(new FragmentViewer(false, false, Set.of("orga"), Set.of("handler"))))
                .containsExactly("operatives");
    }

    private List<String> tabs(final FragmentViewer viewer) {
        return extension.fragments(viewer).stream().map(ProfilePageFragment::tab).toList();
    }

    @Test
    void theListOfTheProfilesHasTheKeyOfTheCommanderFactions() {
        ProfileListKey key = org.mockito.Mockito.mock(ProfileListKey.class);

        assertThat(extension.listKey()).isEmpty();
        extension.setListKey(key);
        assertThat(extension.listKey()).contains(key);
    }

    @Test
    void theDcisAddsNoRuleToExtensionFields() {
        assertThat(extension.violationsOf(null, null, "value")).isEmpty();
    }
}
