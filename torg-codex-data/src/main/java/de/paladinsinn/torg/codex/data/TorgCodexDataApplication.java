/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableTorgData
public class TorgCodexDataApplication {

    static void main(String[] args) {
        SpringApplication.run(TorgCodexDataApplication.class, args);
    }
}
