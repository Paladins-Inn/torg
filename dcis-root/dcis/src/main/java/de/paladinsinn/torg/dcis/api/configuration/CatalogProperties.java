/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.domain.model.Operative;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
    /**
     * The cosms of the Torg Codex that a faction may choose: the slug and the ID in the Torg Codex (the IDs of the
     * open data of the Torg Codex). Cosms without an entry are known to operatives, but no faction has them.
     */
    private Map<String, UUID> cosmIds = defaultCosmIds();

    private static Map<String, UUID> defaultCosmIds() {
        Map<String, UUID> ids = new LinkedHashMap<>();
        ids.put("core-earth", UUID.fromString("f56ffdc1-8637-4ebb-835f-4a39e24f21da"));
        ids.put("aysle", UUID.fromString("6cf031c3-ab0a-4d12-9173-91d74f7c809f"));
        ids.put("cyberpapacy", UUID.fromString("68e5839e-7687-4b9e-881f-efeb0a8aeed8"));
        ids.put("living-land", UUID.fromString("07efcfee-4fb5-4b74-bb30-bf71c927e691"));
        ids.put("nile-empire", UUID.fromString("db0a4833-3c91-46e3-b952-dca689018840"));
        ids.put("orrorsh", UUID.fromString("af5b89f6-755a-4c5d-bc4b-f0d72251cdd1"));
        ids.put("pan-pacifica", UUID.fromString("ac0f5890-cfe3-4a06-8b92-3b46d630544d"));
        ids.put("tharkold", UUID.fromString("59e13c3d-c815-4c40-af50-8b788ecb43ff"));
        return ids;
    }
}
