/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
/**
 * Spring configuration that registers all DriveThruRPG beans.
 * Import via {@link EnableDrivethruRPG}.
 */
@Configuration
@ComponentScan({
    "de.paladinsinn.drivethru"
})
public class DriveThruRPGConfiguration {
}
