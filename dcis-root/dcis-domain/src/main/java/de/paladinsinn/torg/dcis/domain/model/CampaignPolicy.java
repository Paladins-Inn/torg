/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The rules of a campaign (ADR-062). */
public class CampaignPolicy {
    /** Maximum length of the name. */
    public static final int NAME_MAX_LENGTH = 100;
    /** Maximum length of the short description. */
    public static final int SHORT_DESCRIPTION_MAX_LENGTH = 500;

    /**
     * @param campaign the campaign to check.
     * @return the violations found as translatable codes; empty if the campaign is valid.
     */
    public List<Violation> violationsOf(final Campaign campaign) {
        List<Violation> result = new ArrayList<>();
        String name = campaign.getName();
        if (name == null || name.isBlank()) {
            result.add(Violation.of("name", Violation.REQUIRED));
        } else if (name.length() > NAME_MAX_LENGTH) {
            result.add(Violation.of("name", Violation.LENGTH, 1, NAME_MAX_LENGTH));
        }
        String text = campaign.getShortDescription();
        if (text != null && text.length() > SHORT_DESCRIPTION_MAX_LENGTH) {
            result.add(Violation.of("shortDescription", Violation.LENGTH, 0, SHORT_DESCRIPTION_MAX_LENGTH));
        }
        if (campaign.getCed() == null) {
            result.add(Violation.of("ced", Violation.REQUIRED));
        }
        slugs(result, "heroFactions", campaign.getHeroFactions());
        slugs(result, "villainFactions", campaign.getVillainFactions());
        campaign.getVillainFactions().stream().filter(campaign.getHeroFactions()::contains).sorted()
                .forEach(faction -> result.add(Violation.of("villainFactions", Violation.FACTION_ON_BOTH_SIDES, faction)));
        return List.copyOf(result);
    }

    private static void slugs(final List<Violation> result, final String field, final Set<String> factions) {
        if (!factions.stream().allMatch(FactionSlug::isValid)) {
            result.add(Violation.of(field, Violation.PATTERN, FactionSlug.PATTERN));
        }
    }
}
