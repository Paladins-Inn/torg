/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.remote;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * The limits of the image import of the factions ({@code dcis.factions.images.import}, ADR-042). The size limit is the
 * one of the shared image function ({@code torg.images.max-size}).
 */
@Getter
@Setter
@ConfigurationProperties("dcis.factions.images.import")
public class RemoteImageProperties {
    private static final int CONNECT_SECONDS = 3;
    private static final int READ_SECONDS = 5;
    private static final int TOTAL_SECONDS = 10;
    private static final int MAX_REDIRECTS = 3;
    private static final int HTTPS_PORT = 443;

    /** How long a connection may take to open. */
    private Duration connectTimeout = Duration.ofSeconds(CONNECT_SECONDS);
    /** How long the server may stay silent while it answers. */
    private Duration readTimeout = Duration.ofSeconds(READ_SECONDS);
    /** How long one download may take, redirects included. */
    private Duration totalTimeout = Duration.ofSeconds(TOTAL_SECONDS);
    /** How many redirects are followed at most. */
    private int maxRedirects = MAX_REDIRECTS;
    /** The ports that an import URL may use; an URL without port uses 443. */
    private List<Integer> allowedPorts = new ArrayList<>(List.of(HTTPS_PORT));
    /** Further networks in CIDR notation that are never contacted, for example the pod and service networks. */
    private List<String> blockedNetworks = new ArrayList<>();
}
