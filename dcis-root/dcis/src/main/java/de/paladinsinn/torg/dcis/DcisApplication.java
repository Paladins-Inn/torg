/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.dcis.data.EnableDcisData;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/**
 * DCIS -- Delphi Council Information System: the self-contained system managing the operatives (Storm Knights)
 * of the Torganized Play (ADR-033).
 *
 * @author klenkes74
 * @since 1.0.0
 */
@SpringBootApplication
@EnableDcisData
@EnableCaching
public class DcisApplication {
    /**
     * Starts the DCIS.
     *
     * @param args command line arguments.
     */
    public static void main(final String[] args) {
        SpringApplication.run(DcisApplication.class, args);
    }
}
