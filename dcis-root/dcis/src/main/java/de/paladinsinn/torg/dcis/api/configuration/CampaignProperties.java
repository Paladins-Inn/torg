/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.domain.model.FactionSlug;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * The campaigns of the DCIS ({@code dcis.campaign}, ADR-062). The list is closed: only its slugs are scopes of the role
 * groups {@code orga/<campaign-slug>} and {@code judge/<campaign-slug>} (ADR-056).
 *
 * @param slugs the slugs of the campaigns; the first one is the campaign that the DCIS shows and changes.
 */
@ConfigurationProperties(prefix = "dcis.campaign")
public record CampaignProperties(@DefaultValue("delphi-council") List<String> slugs) {
    /** Refuses a list that is empty or contains something else than slugs. */
    public CampaignProperties {
        slugs = List.copyOf(slugs);
        if (slugs.isEmpty() || !slugs.stream().allMatch(FactionSlug::isValid)) {
            throw new IllegalArgumentException("dcis.campaign.slugs needs at least one slug, and only slugs.");
        }
    }

    /**
     * @return the slug of the campaign that the DCIS shows and changes.
     */
    public String current() {
        return slugs.getFirst();
    }
}
