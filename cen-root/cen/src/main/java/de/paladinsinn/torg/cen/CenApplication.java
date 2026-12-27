/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import de.paladinsinn.torg.cen.data.EnableCenData;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Core Earth News -- the news portal of the campaign of the Delphi Council (ADR-065).
 */
@SpringBootApplication
@EnableCenData
@EnableScheduling
public class CenApplication {
    /**
     * Starts Core Earth News.
     *
     * @param args command line arguments.
     */
    public static void main(final String[] args) {
        SpringApplication.run(CenApplication.class, args);
    }
}
