/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.client;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/**
 * Configuration properties for the DriveThruRPG REST client.
 *
 * <pre>
 * drivethru:
 *   base-url: <a href="https://api.drivethrurpg.com/api/vBeta">...</a>
 *   connect-timeout: 5s
 *   read-timeout: 30s
 * </pre>
 */
@ConfigurationProperties(prefix = "drivethru")
@Getter
@Setter
public class DriveThruProperties {

    private static final int DEFAULT_CONNECT_TIMEOUT_SECONDS = 5;
    private static final int DEFAULT_READ_TIMEOUT_SECONDS = 30;

    /** Base URL of the DriveThruRPG REST API. */
    private String baseUrl = "https://api.drivethrurpg.com/api/vBeta";

    /** HTTP connection timeout. */
    private Duration connectTimeout = Duration.ofSeconds(DEFAULT_CONNECT_TIMEOUT_SECONDS);

    /** HTTP read timeout. */
    private Duration readTimeout = Duration.ofSeconds(DEFAULT_READ_TIMEOUT_SECONDS);
}
