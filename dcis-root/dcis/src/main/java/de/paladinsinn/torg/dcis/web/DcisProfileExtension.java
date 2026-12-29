/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileListKey;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * The tabs of the DCIS on the shared profile pages of torg-security (ADR-056, ADR-064). Each tab is a small template
 * that loads its content from the DCIS: the operatives of the profile for every viewer who sees the profile, and the
 * blacklist for the viewers who manage the profile (the owner, the judges, and the admins). The briefings, the reports,
 * and the commander factions show only on a profile with the role commander: the briefings and the reports to the
 * viewers who manage the profile and to the orga, the commander factions to every viewer who sees the profile. The list of
 * the profiles filters and sorts by the commander factions ({@link ProfileListKey}). The DCIS has no
 * extension fields, so it adds no rule of its own to them.
 */
@Component
public class DcisProfileExtension implements ProfileExtension {
    /** The Operatives tab, also reached by its former name {@code handler}. */
    public static final String TAB_OPERATIVES = "operatives";
    /** The Missions tab with the briefings of a commander, also reached by its former name {@code commander}. */
    public static final String TAB_BRIEFINGS = "briefings";
    /** The Reports tab with the reports of a commander. */
    public static final String TAB_REPORTS = "reports";
    /** The Blacklist tab. */
    public static final String TAB_BLACKLIST = "blacklist";
    /** The Commander factions tab. */
    public static final String TAB_COMMANDER_FACTIONS = "commander-factions";

    private static final List<ProfilePageFragment> FRAGMENTS = List.of(
            new ProfilePageFragment(TAB_OPERATIVES, "dcis/profile/operativesTab", "detail.tab.operatives", true),
            new ProfilePageFragment(TAB_BRIEFINGS, "dcis/profile/briefingsTab", "detail.tab.missions"),
            new ProfilePageFragment(TAB_REPORTS, "dcis/profile/reportsTab", "detail.tab.reports"),
            new ProfilePageFragment(TAB_BLACKLIST, "dcis/profile/blacklistTab", "userProfiles.blacklist"),
            new ProfilePageFragment(TAB_COMMANDER_FACTIONS, "dcis/profile/commanderFactionsTab",
                    "userProfiles.commanderFactions.tab", true));

    /** The key of the profile list; {@code null} for none. */
    private ProfileListKey listKey;

    /**
     * @param key the filter and sort key of the profile list.
     */
    @Autowired(required = false)
    void setListKey(final ProfileListKey key) {
        this.listKey = key;
    }

    @Override
    public Optional<ProfileListKey> listKey() {
        return Optional.ofNullable(listKey);
    }

    @Override
    public List<Violation> violationsOf(final UserProfile profile, final ProfileAttributeDefinition definition,
                                        final String value) {
        return List.of();
    }

    @Override
    public List<ProfilePageFragment> fragments() {
        return FRAGMENTS;
    }

    @Override
    public List<ProfilePageFragment> fragments(final FragmentViewer viewer) {
        boolean commander = viewer.profileHas(UserRole.COMMANDER.getGroup());
        boolean readsActivities = viewer.manages() || viewer.viewerHas(UserRole.ORGA.getGroup());
        return FRAGMENTS.stream().filter(fragment -> switch (fragment.tab()) {
            case TAB_OPERATIVES -> true;
            case TAB_BRIEFINGS, TAB_REPORTS -> commander && readsActivities;
            case TAB_COMMANDER_FACTIONS -> commander;
            default -> viewer.manages();
        }).toList();
    }
}
