/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.torgen;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the standalone Torgen scaffold.
 */
@SpringBootApplication
public class TorgenApplication {
    /**
     * Starts Torgen.
     *
     * @param args command line arguments.
     */
    public static void main(final String[] args) {
        SpringApplication.run(TorgenApplication.class, args);
    }
}
