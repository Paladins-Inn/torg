/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.domain.model.Operative;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * The configured part of the DCIS catalog ({@code dcis.catalog}): the default faction and the known cosms. The
 * factions themselves are data objects in the table {@code dcis_faction} (ADR-043). The display names are translated in
 * the catalog bundles.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "dcis.catalog")
public class CatalogProperties {
    /** The faction of requests that name none; the root page redirects to it. */
    private String defaultFaction = Operative.DEFAULT_FACTION;
    /** The slugs of the configured cosms. */
    private List<String> cosms = List.of(Operative.CORE_EARTH);
}
